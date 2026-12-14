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
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FinancialConstants
import com.example.data.model.FinancialTransaction
import com.example.domain.FinancialCalculator
import com.example.domain.TransactionWithBalance
import com.example.ui.FilterState
import com.example.ui.WorkspaceState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStateBox
import com.example.ui.components.InfoHintBanner
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.TabularMoneyStyle

@Composable
fun TransactionsScreen(
    state: WorkspaceState.Ready,
    onUpdateFilters: ((FilterState) -> FilterState) -> Unit,
    onResetFilters: () -> Unit,
    onSaveTransaction: (editingId: String?, tanggal: String, jenis: String, kategori: String, keterangan: String, metode: String, nominal: Long) -> Unit,
    onDeleteTransaction: (FinancialTransaction) -> Unit
) {
    val finColors = LocalFinancialColors.current
    var showEditor by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<FinancialTransaction?>(null) }
    var deletingTx by remember { mutableStateOf<FinancialTransaction?>(null) }
    var showDateFilters by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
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
                            value = state.filters.trxQuery,
                            onValueChange = { q -> onUpdateFilters { it.copy(trxQuery = q) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_transactions_input"),
                            placeholder = { Text("Cari keterangan, kategori, metode...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (state.filters.trxQuery.isNotEmpty()) {
                                    IconButton(onClick = { onUpdateFilters { it.copy(trxQuery = "") } }) {
                                        Icon(Icons.Filled.Clear, contentDescription = "Bersihkan pencarian")
                                    }
                                }
                            },
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("" to "Semua", "Masuk" to "Masuk", "Keluar" to "Keluar").forEach { (valKey, label) ->
                                FilterChip(
                                    selected = state.filters.trxJenis == valKey,
                                    onClick = { onUpdateFilters { it.copy(trxJenis = valKey) } },
                                    label = { Text(label) }
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(onClick = { showDateFilters = !showDateFilters }) {
                                Text(if (showDateFilters) "Tutup Tgl" else "Rentang Tgl")
                            }
                        }

                        if (showDateFilters) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IsoDatePickerField(
                                    label = "Dari",
                                    isoDate = state.filters.trxFromIso,
                                    onDateSelected = { d -> onUpdateFilters { it.copy(trxFromIso = d) } },
                                    allowClear = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IsoDatePickerField(
                                    label = "Sampai",
                                    isoDate = state.filters.trxToIso,
                                    onDateSelected = { d -> onUpdateFilters { it.copy(trxToIso = d) } },
                                    allowClear = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (state.filters.trxQuery.isNotBlank() ||
                            state.filters.trxJenis.isNotBlank() ||
                            state.filters.trxFromIso.isNotBlank() ||
                            state.filters.trxToIso.isNotBlank()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = onResetFilters) {
                                    Text("Reset Filter")
                                }
                            }
                        }
                    }
                }
            }

            // Summary strip
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${state.filteredTransactions.size} transaksi",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = "Saldo: ${FinancialCalculator.formatRupiah(state.cashTotals.saldoAkhir)}",
                                style = TabularMoneyStyle.copy(fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "+${FinancialCalculator.formatRupiah(state.filteredMasukTotal)}",
                                style = TabularMoneyStyle.copy(fontSize = 12.5.sp),
                                color = finColors.income
                            )
                            Text(
                                text = "-${FinancialCalculator.formatRupiah(state.filteredKeluarTotal)}",
                                style = TabularMoneyStyle.copy(fontSize = 12.5.sp),
                                color = finColors.expense
                            )
                        }
                    }
                }
            }

            if (state.filteredTransactions.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 840.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        EmptyStateBox(
                            icon = Icons.Filled.ReceiptLong,
                            title = "Belum ada transaksi",
                            subtitle = "Ketuk tombol + di kanan bawah untuk mencatat pemasukan atau pengeluaran."
                        )
                    }
                }
            } else {
                items(
                    items = state.filteredTransactions.asReversed(),
                    key = { it.transaction.id }
                ) { row ->
                    TransactionRowCard(
                        row = row,
                        onEdit = {
                            editingTx = row.transaction
                            showEditor = true
                        },
                        onDelete = { deletingTx = row.transaction },
                        modifier = Modifier.widthIn(max = 840.dp)
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingTx = null
                showEditor = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_transaction_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Tambah Transaksi")
        }
    }

    if (showEditor) {
        TransactionEditorSheet(
            state = state,
            editing = editingTx,
            onDismiss = { showEditor = false },
            onSave = { tanggal, jenis, kategori, keterangan, metode, nominal ->
                onSaveTransaction(editingTx?.id, tanggal, jenis, kategori, keterangan, metode, nominal)
                showEditor = false
            }
        )
    }

    deletingTx?.let { tx ->
        ConfirmDialog(
            title = "Hapus Transaksi",
            message = "Hapus transaksi \"${tx.keterangan}\" senilai ${FinancialCalculator.formatRupiah(tx.nominal)}?",
            confirmText = "Hapus",
            isDestructive = true,
            onConfirm = {
                onDeleteTransaction(tx)
                deletingTx = null
            },
            onDismiss = { deletingTx = null }
        )
    }
}

@Composable
private fun TransactionRowCard(
    row: TransactionWithBalance,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val finColors = LocalFinancialColors.current
    val tx = row.transaction
    val isMasuk = tx.jenis == "Masuk"

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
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
                        text = tx.jenis,
                        backgroundColor = if (isMasuk) finColors.incomeContainer else finColors.expenseContainer,
                        contentColor = if (isMasuk) finColors.income else finColors.expense
                    )
                    Text(
                        text = "${FinancialCalculator.formatTanggalIndo(tx.tanggal)} • ${FinancialCalculator.namaHari(tx.tanggal)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${if (isMasuk) "+" else "-"}${FinancialCalculator.formatRupiah(tx.nominal)}",
                    style = TabularMoneyStyle.copy(fontSize = 15.sp),
                    color = if (isMasuk) finColors.income else finColors.expense
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = tx.keterangan,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${tx.kategori} • ${tx.metode} • Oleh: ${tx.oleh}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saldo berjalan: ${FinancialCalculator.formatRupiah(row.runningBalance)}",
                    style = TabularMoneyStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    color = if (row.runningBalance < 0) finColors.expense else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = "Ubah transaksi",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Hapus transaksi",
                            tint = finColors.expense
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionEditorSheet(
    state: WorkspaceState.Ready,
    editing: FinancialTransaction?,
    onDismiss: () -> Unit,
    onSave: (tanggal: String, jenis: String, kategori: String, keterangan: String, metode: String, nominal: Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val finColors = LocalFinancialColors.current

    var jenis by remember { mutableStateOf(editing?.jenis ?: "Masuk") }
    var tanggal by remember { mutableStateOf(editing?.tanggal ?: FinancialCalculator.todayIso()) }
    val activeCats = remember(jenis, state.categoriesIn, state.categoriesOut) {
        val base = (if (jenis == "Masuk") state.categoriesIn else state.categoriesOut).map { it.nama }
        val editCat = editing?.kategori
        if (!editCat.isNullOrBlank() && editCat !in base) base + editCat else base
    }
    var kategori by remember(jenis) {
        mutableStateOf(
            if (editing != null && editing.jenis == jenis) editing.kategori
            else activeCats.firstOrNull().orEmpty()
        )
    }
    var metode by remember { mutableStateOf(editing?.metode ?: FinancialConstants.METODE_BAYAR.first()) }
    var nominalText by remember { mutableStateOf(editing?.nominal?.toString() ?: "") }
    var keterangan by remember { mutableStateOf(editing?.keterangan ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var catExpanded by remember { mutableStateOf(false) }
    var metodeExpanded by remember { mutableStateOf(false) }

    val allCats = state.categoriesIn + state.categoriesOut
    val kelompok = FinancialCalculator.resolveKelompok(allCats, jenis, kategori)
    val isNonOp = kelompok == "Bukan Pendapatan" || kelompok == "Bukan Biaya"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editing == null) "Tambah Transaksi" else "Ubah Transaksi",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("Masuk" to "Uang Masuk", "Keluar" to "Uang Keluar").forEachIndexed { idx, (key, label) ->
                    SegmentedButton(
                        selected = jenis == key,
                        onClick = { jenis = key },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                    ) {
                        Text(label)
                    }
                }
            }

            IsoDatePickerField(
                label = "Tanggal *",
                isoDate = tanggal,
                onDateSelected = { tanggal = it }
            )

            ExposedDropdownMenuBox(
                expanded = catExpanded,
                onExpandedChange = { catExpanded = !catExpanded }
            ) {
                OutlinedTextField(
                    value = kategori,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kategori *") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = catExpanded,
                    onDismissRequest = { catExpanded = false }
                ) {
                    activeCats.forEach { catName ->
                        DropdownMenuItem(
                            text = { Text(catName) },
                            onClick = {
                                kategori = catName
                                catExpanded = false
                            }
                        )
                    }
                }
            }

            InfoHintBanner(
                text = if (isNonOp) {
                    "Kategori ini masuk kelompok $kelompok — tercatat di buku kas, tidak dihitung di Laba Rugi."
                } else {
                    "Kategori ini masuk kelompok $kelompok di laporan Laba Rugi."
                },
                isWarning = isNonOp
            )

            ExposedDropdownMenuBox(
                expanded = metodeExpanded,
                onExpandedChange = { metodeExpanded = !metodeExpanded }
            ) {
                OutlinedTextField(
                    value = metode,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Metode Bayar") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = metodeExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = metodeExpanded,
                    onDismissRequest = { metodeExpanded = false }
                ) {
                    FinancialConstants.METODE_BAYAR.forEach { m ->
                        DropdownMenuItem(
                            text = { Text(m) },
                            onClick = {
                                metode = m
                                metodeExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = nominalText,
                onValueChange = { input -> nominalText = input.filter { it.isDigit() } },
                label = { Text("Nominal (Rp) *") },
                placeholder = { Text("0") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_nominal_input")
            )

            OutlinedTextField(
                value = keterangan,
                onValueChange = { keterangan = it },
                label = { Text("Keterangan / Catatan *") },
                placeholder = { Text("Contoh: Penjualan 20 pcs ke Toko Melati") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_keterangan_input")
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    color = finColors.expense,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = {
                        val nom = nominalText.toLongOrNull() ?: 0L
                        when {
                            tanggal.isBlank() -> errorMsg = "Tanggal wajib diisi"
                            kategori.isBlank() -> errorMsg = "Kategori wajib dipilih"
                            nom <= 0L -> errorMsg = "Nominal harus lebih dari 0"
                            keterangan.isBlank() -> errorMsg = "Keterangan wajib diisi"
                            else -> onSave(tanggal, jenis, kategori, keterangan.trim(), metode, nom)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (jenis == "Masuk") finColors.income else finColors.expense
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tx_save_button")
                ) {
                    Text(if (editing == null) "Simpan" else "Perbarui")
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
