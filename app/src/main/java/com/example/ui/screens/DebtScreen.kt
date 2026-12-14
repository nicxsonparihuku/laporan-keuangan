package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DebtPayment
import com.example.domain.DebtStatus
import com.example.domain.DebtWithStatus
import com.example.domain.FinancialCalculator
import com.example.ui.FilterState
import com.example.ui.WorkspaceState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStateBox
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.TabularMoneyStyle

@Composable
fun DebtScreen(
    state: WorkspaceState.Ready,
    onUpdateFilters: ((FilterState) -> FilterState) -> Unit,
    onSaveDebt: (editing: DebtWithStatus?, tipe: String, pihak: String, tanggal: String, tempo: String?, nominal: Long, keterangan: String) -> Unit,
    onDeleteDebt: (DebtWithStatus) -> Unit,
    onRecordPayment: (item: DebtWithStatus, tanggal: String, nominal: Long, catatan: String, recordInCashBook: Boolean, cashCategory: String) -> Unit,
    onDeletePayment: (DebtPayment) -> Unit
) {
    val finColors = LocalFinancialColors.current
    var showEditor by remember { mutableStateOf(false) }
    var editingDebt by remember { mutableStateOf<DebtWithStatus?>(null) }
    var paymentTargetId by remember { mutableStateOf<String?>(null) }
    var deletingDebt by remember { mutableStateOf<DebtWithStatus?>(null) }

    val paymentTarget = remember(paymentTargetId, state.debtsAll) {
        state.debtsAll.firstOrNull { it.debt.id == paymentTargetId }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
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
                            label = "Piutang Aktif",
                            value = FinancialCalculator.formatRupiah(state.debtSummary.totalPiutangSisa),
                            subtitle = "${state.debtSummary.activePiutangCount} belum tertagih",
                            accentColor = finColors.income,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            label = "Hutang Aktif",
                            value = FinancialCalculator.formatRupiah(state.debtSummary.totalHutangSisa),
                            subtitle = "${state.debtSummary.activeHutangCount} belum dibayar",
                            accentColor = finColors.expense,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val net = state.debtSummary.totalPiutangSisa - state.debtSummary.totalHutangSisa
                        KpiMetricCard(
                            label = "Posisi Bersih",
                            value = FinancialCalculator.formatRupiah(net),
                            subtitle = "Piutang - Hutang",
                            accentColor = finColors.gold,
                            valueColor = if (net >= 0) finColors.income else finColors.expense,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            label = "Perlu Tindak Lanjut",
                            value = "${state.debtSummary.perluTindakCount}",
                            subtitle = "${state.debtSummary.terlambatCount} lewat tempo",
                            accentColor = finColors.expense,
                            valueColor = if (state.debtSummary.terlambatCount > 0) finColors.expense else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Search & Filter Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        OutlinedTextField(
                            value = state.filters.hpQuery,
                            onValueChange = { q -> onUpdateFilters { it.copy(hpQuery = q) } },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Cari pihak atau keterangan...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (state.filters.hpQuery.isNotEmpty()) {
                                    IconButton(onClick = { onUpdateFilters { it.copy(hpQuery = "") } }) {
                                        Icon(Icons.Filled.Clear, contentDescription = "Bersihkan pencarian")
                                    }
                                }
                            },
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("" to "Semua", "Piutang" to "Piutang", "Hutang" to "Hutang").forEach { (k, lbl) ->
                                FilterChip(
                                    selected = state.filters.hpJenis == k,
                                    onClick = { onUpdateFilters { it.copy(hpJenis = k) } },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("" to "Semua Status", "Belum Lunas" to "Belum Lunas", "Terlambat" to "Terlambat", "Lunas" to "Lunas").forEach { (k, lbl) ->
                                FilterChip(
                                    selected = state.filters.hpStatus == k,
                                    onClick = { onUpdateFilters { it.copy(hpStatus = k) } },
                                    label = { Text(lbl, maxLines = 1) }
                                )
                            }
                        }
                    }
                }
            }

            if (state.debtsFiltered.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 840.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        EmptyStateBox(
                            icon = Icons.Filled.Handshake,
                            title = "Belum ada hutang atau piutang",
                            subtitle = "Ketuk tombol + untuk mencatat piutang pelanggan atau hutang ke supplier."
                        )
                    }
                }
            } else {
                items(
                    items = state.debtsFiltered,
                    key = { it.debt.id }
                ) { item ->
                    DebtItemCard(
                        item = item,
                        onPay = { paymentTargetId = item.debt.id },
                        onEdit = {
                            editingDebt = item
                            showEditor = true
                        },
                        onDelete = { deletingDebt = item },
                        modifier = Modifier.widthIn(max = 840.dp)
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingDebt = null
                showEditor = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_debt_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Tambah Hutang / Piutang")
        }
    }

    if (showEditor) {
        DebtEditorSheet(
            editing = editingDebt,
            onDismiss = { showEditor = false },
            onSave = { tipe, pihak, tanggal, tempo, nominal, keterangan ->
                onSaveDebt(editingDebt, tipe, pihak, tanggal, tempo, nominal, keterangan)
                showEditor = false
            }
        )
    }

    if (paymentTarget != null) {
        DebtPaymentSheet(
            state = state,
            item = paymentTarget,
            onDismiss = { paymentTargetId = null },
            onRecordPayment = { tgl, nom, cat, keKas, kasKat ->
                onRecordPayment(paymentTarget, tgl, nom, cat, keKas, kasKat)
            },
            onDeletePayment = onDeletePayment
        )
    }

    deletingDebt?.let { target ->
        ConfirmDialog(
            title = "Hapus ${target.debt.tipe}",
            message = "Hapus ${target.debt.tipe.lowercase()} \"${target.debt.pihak}\" senilai ${FinancialCalculator.formatRupiah(target.debt.nominal)}?",
            confirmText = "Hapus",
            isDestructive = true,
            onConfirm = {
                onDeleteDebt(target)
                deletingDebt = null
            },
            onDismiss = { deletingDebt = null }
        )
    }
}

@Composable
private fun DebtItemCard(
    item: DebtWithStatus,
    onPay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val finColors = LocalFinancialColors.current
    val d = item.debt
    val isPiutang = d.tipe == "Piutang"

    val (statusBg, statusFg) = when (item.status) {
        DebtStatus.LUNAS -> finColors.incomeContainer to finColors.income
        DebtStatus.TERLAMBAT -> finColors.expenseContainer to finColors.expense
        DebtStatus.SEGERA -> finColors.goldContainer to finColors.gold
        DebtStatus.BELUM_LUNAS -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        text = d.tipe,
                        backgroundColor = if (isPiutang) finColors.incomeContainer else finColors.expenseContainer,
                        contentColor = if (isPiutang) finColors.income else finColors.expense
                    )
                    StatusPill(
                        text = item.status.label,
                        backgroundColor = statusBg,
                        contentColor = statusFg
                    )
                }
                Text(
                    text = FinancialCalculator.formatRupiah(d.nominal),
                    style = TabularMoneyStyle.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = d.pihak,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = d.keterangan,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Tgl: ${FinancialCalculator.formatTanggalIndo(d.tanggal)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val dueLabel = if (d.tempo.isNullOrBlank()) {
                    "Tanpa jatuh tempo"
                } else {
                    val base = "Tempo: ${FinancialCalculator.formatTanggalIndo(d.tempo)}"
                    val diff = item.dueDaysDiff
                    if (diff != null && item.status != DebtStatus.LUNAS) {
                        when {
                            diff > 0 -> "$base (Lewat $diff hr)"
                            diff == 0 -> "$base (Hari ini)"
                            else -> "$base (${-diff} hr lagi)"
                        }
                    } else base
                }
                Text(
                    text = dueLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.status == DebtStatus.TERLAMBAT) finColors.expense else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { item.progressPercent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50)),
                color = finColors.income,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Dibayar: ${FinancialCalculator.formatRupiah(item.sudahBayar)} (${item.progressPercent}%)",
                    style = MaterialTheme.typography.bodySmall,
                    color = finColors.income
                )
                Text(
                    text = "Sisa: ${FinancialCalculator.formatRupiah(item.sisa)}",
                    style = TabularMoneyStyle.copy(fontSize = 12.5.sp),
                    color = if (item.sisa > 0) finColors.expense else finColors.income
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPay,
                    enabled = item.sisa > 0L || item.payments.isNotEmpty()
                ) {
                    Icon(Icons.Filled.Payments, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (item.sisa > 0L) "Catat Bayar" else "Riwayat (${item.payments.size})")
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "Ubah", tint = MaterialTheme.colorScheme.secondary)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "Hapus", tint = finColors.expense)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DebtEditorSheet(
    editing: DebtWithStatus?,
    onDismiss: () -> Unit,
    onSave: (tipe: String, pihak: String, tanggal: String, tempo: String?, nominal: Long, keterangan: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val finColors = LocalFinancialColors.current

    var tipe by remember { mutableStateOf(editing?.debt?.tipe ?: "Piutang") }
    var pihak by remember { mutableStateOf(editing?.debt?.pihak ?: "") }
    var tanggal by remember { mutableStateOf(editing?.debt?.tanggal ?: FinancialCalculator.todayIso()) }
    var tempo by remember { mutableStateOf(editing?.debt?.tempo ?: "") }
    var nominalText by remember { mutableStateOf(editing?.debt?.nominal?.toString() ?: "") }
    var keterangan by remember { mutableStateOf(editing?.debt?.keterangan ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editing == null) "Tambah Hutang / Piutang" else "Ubah Hutang / Piutang",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("Piutang" to "Piutang (Org Berhutang)", "Hutang" to "Hutang (Kita Berhutang)").forEachIndexed { idx, (k, lbl) ->
                    SegmentedButton(
                        selected = tipe == k,
                        onClick = { tipe = k },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                    ) {
                        Text(lbl, maxLines = 1)
                    }
                }
            }

            OutlinedTextField(
                value = pihak,
                onValueChange = { pihak = it },
                label = { Text("Nama Pihak *") },
                placeholder = { Text("Nama pelanggan / supplier") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IsoDatePickerField(
                    label = "Tanggal *",
                    isoDate = tanggal,
                    onDateSelected = { tanggal = it },
                    modifier = Modifier.weight(1f)
                )
                IsoDatePickerField(
                    label = "Jatuh Tempo",
                    isoDate = tempo,
                    onDateSelected = { tempo = it },
                    allowClear = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = nominalText,
                onValueChange = { s -> nominalText = s.filter { it.isDigit() } },
                label = { Text("Nominal (Rp) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = keterangan,
                onValueChange = { keterangan = it },
                label = { Text("Keterangan *") },
                placeholder = { Text("Contoh: Penjualan tempo 30 hari (nota #0034)") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMsg != null) {
                Text(errorMsg ?: "", color = finColors.expense, style = MaterialTheme.typography.bodySmall)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Batal")
                }
                Button(
                    onClick = {
                        val nom = nominalText.toLongOrNull() ?: 0L
                        when {
                            pihak.isBlank() -> errorMsg = "Nama pihak wajib diisi"
                            tanggal.isBlank() -> errorMsg = "Tanggal transaksi wajib diisi"
                            tempo.isNotBlank() && tempo < tanggal -> errorMsg = "Jatuh tempo tidak boleh sebelum tanggal transaksi"
                            nom <= 0L -> errorMsg = "Nominal harus lebih dari 0"
                            editing != null && nom < editing.sudahBayar -> errorMsg = "Nominal lebih kecil dari total pembayaran (${FinancialCalculator.formatRupiah(editing.sudahBayar)})"
                            keterangan.isBlank() -> errorMsg = "Keterangan wajib diisi"
                            else -> onSave(tipe, pihak.trim(), tanggal, tempo.ifBlank { null }, nom, keterangan.trim())
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (editing == null) "Simpan" else "Perbarui")
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DebtPaymentSheet(
    state: WorkspaceState.Ready,
    item: DebtWithStatus,
    onDismiss: () -> Unit,
    onRecordPayment: (tanggal: String, nominal: Long, catatan: String, recordInCashBook: Boolean, cashCategory: String) -> Unit,
    onDeletePayment: (DebtPayment) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val finColors = LocalFinancialColors.current
    val d = item.debt

    val catOptions = remember(d.tipe, state.categoriesIn, state.categoriesOut) {
        (if (d.tipe == "Piutang") state.categoriesIn else state.categoriesOut).map { it.nama }
    }
    val defaultCat = if (d.tipe == "Piutang") "Pelunasan Piutang" else "Pembayaran Hutang"

    var tgl by remember { mutableStateOf(FinancialCalculator.todayIso()) }
    var nominalText by remember(item.sisa) { mutableStateOf(if (item.sisa > 0L) item.sisa.toString() else "") }
    var catatan by remember { mutableStateOf("") }
    var recordInCashBook by remember { mutableStateOf(true) }
    var cashCategory by remember {
        mutableStateOf(catOptions.firstOrNull { it == defaultCat } ?: catOptions.firstOrNull().orEmpty())
    }
    var catExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (d.tipe == "Piutang") "Terima Pembayaran Piutang" else "Bayar Hutang",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(d.pihak, style = MaterialTheme.typography.titleSmall)
                    Text(d.keterangan, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Nominal: ${FinancialCalculator.formatRupiah(d.nominal)} • Sudah bayar: ${FinancialCalculator.formatRupiah(item.sudahBayar)} • Sisa: ${FinancialCalculator.formatRupiah(item.sisa)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.sisa > 0) finColors.expense else finColors.income
                    )
                }
            }

            if (item.sisa > 0L) {
                IsoDatePickerField(label = "Tanggal Bayar *", isoDate = tgl, onDateSelected = { tgl = it })
                OutlinedTextField(
                    value = nominalText,
                    onValueChange = { s -> nominalText = s.filter { it.isDigit() } },
                    label = { Text("Nominal Bayar (Rp) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = catatan,
                    onValueChange = { catatan = it },
                    label = { Text("Catatan") },
                    placeholder = { Text("Contoh: cicilan ke-2 via transfer") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(checked = recordInCashBook, onCheckedChange = { recordInCashBook = it })
                    Text(
                        text = "Catat juga ke Buku Kas",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (recordInCashBook) {
                    ExposedDropdownMenuBox(
                        expanded = catExpanded,
                        onExpandedChange = { catExpanded = !catExpanded }
                    ) {
                        OutlinedTextField(
                            value = cashCategory,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Kategori di Buku Kas") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = catExpanded,
                            onDismissRequest = { catExpanded = false }
                        ) {
                            catOptions.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt) },
                                    onClick = {
                                        cashCategory = opt
                                        catExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg ?: "", color = finColors.expense, style = MaterialTheme.typography.bodySmall)
                }

                Button(
                    onClick = {
                        val nom = nominalText.toLongOrNull() ?: 0L
                        when {
                            tgl.isBlank() -> errorMsg = "Tanggal bayar wajib diisi"
                            nom <= 0L -> errorMsg = "Nominal harus lebih dari 0"
                            nom > item.sisa -> errorMsg = "Nominal melebihi sisa (${FinancialCalculator.formatRupiah(item.sisa)})"
                            else -> {
                                errorMsg = null
                                onRecordPayment(tgl, nom, catatan.trim(), recordInCashBook, cashCategory)
                                catatan = ""
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = finColors.income),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Simpan Pembayaran")
                }
            }

            if (item.payments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "RIWAYAT PEMBAYARAN",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                item.payments.forEach { pay ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${FinancialCalculator.formatTanggalIndo(pay.tanggal)} • ${FinancialCalculator.formatRupiah(pay.nominal)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (pay.catatan.isNotBlank()) {
                                Text(
                                    text = pay.catatan,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onDeletePayment(pay) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Hapus pembayaran", tint = finColors.expense)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                }
            }

            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Tutup")
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
