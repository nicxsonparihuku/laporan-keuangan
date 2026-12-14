package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.ActivityLog
import com.example.data.model.BusinessSettings
import com.example.data.model.CategoryItem
import com.example.data.model.DebtPayment
import com.example.data.model.DebtReceivable
import com.example.data.model.FinancialConstants
import com.example.data.model.FinancialTransaction
import com.example.data.model.PeriodNote
import com.example.domain.FinancialCalculator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class FinancialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeSettings(userId: String): Flow<BusinessSettings> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        BusinessSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: BusinessSettings(id = userId, userId = userId)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeTransactions(userId: String): Flow<List<FinancialTransaction>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/transactions"
        emitAll(
            userDoc(userId).collection("transactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FinancialTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeDebts(userId: String): Flow<List<DebtReceivable>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/debts"
        emitAll(
            userDoc(userId).collection("debts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        DebtReceivable::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeDebtPayments(userId: String): Flow<List<DebtPayment>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/debt_payments"
        emitAll(
            userDoc(userId).collection("debt_payments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        DebtPayment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeCategories(userId: String): Flow<List<CategoryItem>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/categories"
        emitAll(
            userDoc(userId).collection("categories")
                .orderBy("sortOrder", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CategoryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observePeriodNotes(userId: String): Flow<Map<String, PeriodNote>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/period_notes"
        emitAll(
            userDoc(userId).collection("period_notes")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        PeriodNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).associateBy { it.id }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeActivityLogs(userId: String): Flow<List<ActivityLog>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/activity_logs"
        emitAll(
            userDoc(userId).collection("activity_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ActivityLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    suspend fun ensureInitialWorkspace(userId: String, defaultOperatorName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Akun aktif berubah." }
            val userSnap = userDoc(uid).get().await()
            val catSnap = userDoc(uid).collection("categories").limit(1).get().await()
            if (userSnap.exists() && !catSnap.isEmpty) {
                return Result.success(Unit)
            }
            val batch = db.batch()
            if (!userSnap.exists()) {
                val safeOperator = defaultOperatorName.trim().ifBlank { "Pemilik" }.take(80)
                batch.set(
                    userDoc(uid),
                    mapOf(
                        "userId" to uid,
                        "namaUsaha" to "",
                        "saldoAwal" to 0L,
                        "catatanUmum" to "",
                        "operatorName" to safeOperator,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (catSnap.isEmpty) {
                var order = 0L
                FinancialConstants.DEFAULT_KATEGORI_MASUK.forEach { (nama, kel) ->
                    val ref = userDoc(uid).collection("categories").document()
                    batch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "nama" to nama,
                            "jenis" to "Masuk",
                            "kelompok" to kel,
                            "sortOrder" to order++,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                FinancialConstants.DEFAULT_KATEGORI_KELUAR.forEach { (nama, kel) ->
                    val ref = userDoc(uid).collection("categories").document()
                    batch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "nama" to nama,
                            "jenis" to "Keluar",
                            "kelompok" to kel,
                            "sortOrder" to order++,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        userId: String,
        namaUsaha: String,
        saldoAwal: Long,
        catatanUmum: String,
        operatorName: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeNama = namaUsaha.trim().take(100)
            val safeSaldo = saldoAwal.coerceIn(-1_000_000_000_000L, 1_000_000_000_000L)
            val safeCatatan = catatanUmum.take(4000)
            val safeOperator = operatorName.trim().ifBlank { "Pemilik" }.take(80)
            userDoc(uid).update(
                mapOf(
                    "namaUsaha" to safeNama,
                    "saldoAwal" to safeSaldo,
                    "catatanUmum" to safeCatatan,
                    "operatorName" to safeOperator,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addTransaction(
        userId: String,
        tanggal: String,
        jenis: String,
        kategori: String,
        keterangan: String,
        metode: String,
        nominal: Long,
        oleh: String
    ): Result<Unit> {
        var path = "users/$userId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(tanggal.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) { "Format tanggal harus YYYY-MM-DD" }
            require(jenis == "Masuk" || jenis == "Keluar") { "Jenis transaksi tidak valid" }
            require(kategori.isNotBlank() && kategori.length <= 80) { "Kategori wajib diisi" }
            require(keterangan.isNotBlank() && keterangan.length <= 300) { "Keterangan wajib diisi" }
            require(nominal > 0L && nominal <= 1_000_000_000_000L) { "Nominal harus lebih dari 0" }
            val safeMetode = metode.trim().ifBlank { "Tunai" }.take(60)
            val safeOleh = oleh.trim().ifBlank { "Pemilik" }.take(80)

            val batch = db.batch()
            val txRef = userDoc(uid).collection("transactions").document()
            path = txRef.path
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "tanggal" to tanggal,
                    "jenis" to jenis,
                    "kategori" to kategori.trim().take(80),
                    "keterangan" to keterangan.trim().take(300),
                    "metode" to safeMetode,
                    "nominal" to nominal,
                    "oleh" to safeOleh,
                    "clientTs" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            addLogToBatch(batch, uid, safeOleh, "Menambah ${jenis.lowercase()} ${FinancialCalculator.formatRupiah(nominal)} — ${keterangan.trim().take(120)}")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        userId: String,
        transactionId: String,
        tanggal: String,
        jenis: String,
        kategori: String,
        keterangan: String,
        metode: String,
        nominal: Long,
        oleh: String
    ): Result<Unit> {
        val path = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(transactionId.isNotBlank())
            require(tanggal.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) { "Format tanggal tidak valid" }
            require(jenis == "Masuk" || jenis == "Keluar")
            require(kategori.isNotBlank() && kategori.length <= 80)
            require(keterangan.isNotBlank() && keterangan.length <= 300)
            require(nominal > 0L && nominal <= 1_000_000_000_000L)

            val batch = db.batch()
            val txRef = userDoc(uid).collection("transactions").document(transactionId)
            batch.update(
                txRef,
                mapOf(
                    "tanggal" to tanggal,
                    "jenis" to jenis,
                    "kategori" to kategori.trim().take(80),
                    "keterangan" to keterangan.trim().take(300),
                    "metode" to metode.trim().ifBlank { "Tunai" }.take(60),
                    "nominal" to nominal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            addLogToBatch(batch, uid, oleh, "Mengubah transaksi ${FinancialCalculator.formatRupiah(nominal)} — ${keterangan.trim().take(120)}")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(userId: String, tx: FinancialTransaction, oleh: String): Result<Unit> {
        val path = "users/$userId/transactions/${tx.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(tx.id.isNotBlank())
            val batch = db.batch()
            batch.delete(userDoc(uid).collection("transactions").document(tx.id))
            addLogToBatch(batch, uid, oleh, "Menghapus transaksi ${FinancialCalculator.formatRupiah(tx.nominal)} — ${tx.keterangan.take(120)}")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addDebt(
        userId: String,
        tipe: String,
        pihak: String,
        tanggal: String,
        tempo: String?,
        nominal: Long,
        keterangan: String,
        oleh: String
    ): Result<Unit> {
        var path = "users/$userId/debts"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(tipe == "Piutang" || tipe == "Hutang")
            require(pihak.isNotBlank() && pihak.length <= 120) { "Nama pihak wajib diisi" }
            require(tanggal.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) { "Tanggal wajib diisi" }
            val cleanTempo = tempo?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanTempo != null) {
                require(cleanTempo.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) { "Format jatuh tempo tidak valid" }
                require(cleanTempo >= tanggal) { "Jatuh tempo tidak boleh sebelum tanggal transaksi" }
            }
            require(nominal > 0L && nominal <= 1_000_000_000_000L) { "Nominal harus lebih dari 0" }
            require(keterangan.isNotBlank() && keterangan.length <= 300) { "Keterangan wajib diisi" }
            val safeOleh = oleh.trim().ifBlank { "Pemilik" }.take(80)

            val batch = db.batch()
            val ref = userDoc(uid).collection("debts").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "tipe" to tipe,
                "pihak" to pihak.trim().take(120),
                "tanggal" to tanggal,
                "tempo" to cleanTempo,
                "nominal" to nominal,
                "keterangan" to keterangan.trim().take(300),
                "oleh" to safeOleh,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(ref, payload)
            addLogToBatch(batch, uid, safeOleh, "Menambah ${tipe.lowercase()} ${pihak.trim().take(60)} ${FinancialCalculator.formatRupiah(nominal)}")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDebt(
        userId: String,
        debtId: String,
        tipe: String,
        pihak: String,
        tanggal: String,
        tempo: String?,
        nominal: Long,
        alreadyPaid: Long,
        keterangan: String,
        oleh: String
    ): Result<Unit> {
        val path = "users/$userId/debts/$debtId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(debtId.isNotBlank())
            require(nominal >= alreadyPaid) { "Nominal lebih kecil dari total pembayaran (${FinancialCalculator.formatRupiah(alreadyPaid)})" }
            val cleanTempo = tempo?.trim()?.takeIf { it.isNotEmpty() } ?: ""
            if (cleanTempo.isNotEmpty()) {
                require(cleanTempo >= tanggal) { "Jatuh tempo tidak boleh sebelum tanggal transaksi" }
            }
            val batch = db.batch()
            batch.update(
                userDoc(uid).collection("debts").document(debtId),
                mapOf(
                    "tipe" to tipe,
                    "pihak" to pihak.trim().take(120),
                    "tanggal" to tanggal,
                    "tempo" to cleanTempo,
                    "nominal" to nominal,
                    "keterangan" to keterangan.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            addLogToBatch(batch, uid, oleh, "Mengubah ${tipe.lowercase()} ${pihak.trim().take(60)} ${FinancialCalculator.formatRupiah(nominal)}")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDebt(
        userId: String,
        debt: DebtReceivable,
        payments: List<DebtPayment>,
        oleh: String
    ): Result<Unit> {
        val path = "users/$userId/debts/${debt.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val batch = db.batch()
            batch.delete(userDoc(uid).collection("debts").document(debt.id))
            payments.forEach { p ->
                batch.delete(userDoc(uid).collection("debt_payments").document(p.id))
            }
            addLogToBatch(batch, uid, oleh, "Menghapus ${debt.tipe.lowercase()} ${debt.pihak}")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addDebtPayment(
        userId: String,
        debt: DebtReceivable,
        remainingBefore: Long,
        tanggal: String,
        nominal: Long,
        catatan: String,
        recordInCashBook: Boolean,
        cashCategory: String,
        oleh: String
    ): Result<Unit> {
        var path = "users/$userId/debt_payments"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(tanggal.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) { "Tanggal bayar tidak valid" }
            require(nominal > 0L && nominal <= remainingBefore) {
                "Nominal harus antara Rp 1 dan sisa ${FinancialCalculator.formatRupiah(remainingBefore)}"
            }
            val safeOleh = oleh.trim().ifBlank { "Pemilik" }.take(80)
            val batch = db.batch()
            val payRef = userDoc(uid).collection("debt_payments").document()
            path = payRef.path

            var linkedTxId: String? = null
            if (recordInCashBook) {
                val txRef = userDoc(uid).collection("transactions").document()
                linkedTxId = txRef.id
                val jenis = if (debt.tipe == "Piutang") "Masuk" else "Keluar"
                val prefix = if (debt.tipe == "Piutang") "Pelunasan piutang " else "Pembayaran hutang "
                val notePart = if (catatan.isNotBlank()) " — ${catatan.trim()}" else ""
                val ket = "$prefix${debt.pihak}$notePart [otomatis]".take(300)
                batch.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "tanggal" to tanggal,
                        "jenis" to jenis,
                        "kategori" to cashCategory.ifBlank { if (debt.tipe == "Piutang") "Pelunasan Piutang" else "Pembayaran Hutang" },
                        "keterangan" to ket,
                        "metode" to "Tunai",
                        "nominal" to nominal,
                        "oleh" to safeOleh,
                        "clientTs" to System.currentTimeMillis(),
                        "hpId" to debt.id,
                        "bayarId" to payRef.id,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val payMap = mapOf(
                "userId" to uid,
                "debtId" to debt.id,
                "tanggal" to tanggal,
                "nominal" to nominal,
                "catatan" to catatan.trim().take(300),
                "linkedTxId" to linkedTxId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(payRef, payMap)

            addLogToBatch(
                batch,
                uid,
                safeOleh,
                "Pembayaran ${debt.tipe.lowercase()} ${debt.pihak} ${FinancialCalculator.formatRupiah(nominal)}"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDebtPayment(
        userId: String,
        payment: DebtPayment,
        oleh: String
    ): Result<Unit> {
        val path = "users/$userId/debt_payments/${payment.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val batch = db.batch()
            batch.delete(userDoc(uid).collection("debt_payments").document(payment.id))
            if (!payment.linkedTxId.isNullOrBlank()) {
                batch.delete(userDoc(uid).collection("transactions").document(payment.linkedTxId))
            }
            addLogToBatch(batch, uid, oleh, "Menghapus catatan pembayaran ${FinancialCalculator.formatRupiah(payment.nominal)}")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addCategory(
        userId: String,
        nama: String,
        jenis: String,
        kelompok: String,
        sortOrder: Long,
        oleh: String
    ): Result<Unit> {
        var path = "users/$userId/categories"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanName = nama.trim().take(80)
            require(cleanName.isNotEmpty()) { "Nama kategori kosong" }
            val batch = db.batch()
            val ref = userDoc(uid).collection("categories").document()
            path = ref.path
            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "nama" to cleanName,
                    "jenis" to jenis,
                    "kelompok" to kelompok,
                    "sortOrder" to sortOrder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            addLogToBatch(batch, uid, oleh, "Menambah kategori $cleanName ($jenis)")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCategoryGroup(
        userId: String,
        category: CategoryItem,
        newKelompok: String,
        oleh: String
    ): Result<Unit> {
        val path = "users/$userId/categories/${category.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val batch = db.batch()
            batch.update(
                userDoc(uid).collection("categories").document(category.id),
                mapOf(
                    "kelompok" to newKelompok,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            addLogToBatch(batch, uid, oleh, "Mengubah kelompok \"${category.nama}\" -> $newKelompok")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(
        userId: String,
        category: CategoryItem,
        oleh: String
    ): Result<Unit> {
        val path = "users/$userId/categories/${category.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val batch = db.batch()
            batch.delete(userDoc(uid).collection("categories").document(category.id))
            addLogToBatch(batch, uid, oleh, "Menghapus kategori ${category.nama}")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun savePeriodNote(userId: String, noteKey: String, content: String): Result<Unit> {
        val path = "users/$userId/period_notes/$noteKey"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(noteKey.matches(Regex("^[a-zA-Z0-9_\\-]+$")))
            val ref = userDoc(uid).collection("period_notes").document(noteKey)
            val clean = content.trim().take(1000)
            if (clean.isEmpty()) {
                ref.delete().await()
            } else {
                val snap = ref.get().await()
                if (snap.exists()) {
                    ref.update(
                        mapOf(
                            "content" to clean,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    ref.set(
                        mapOf(
                            "userId" to uid,
                            "content" to clean,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun loadSampleData(
        userId: String,
        currentSettings: BusinessSettings,
        oleh: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val now = Calendar.getInstance()
            val y = now.get(Calendar.YEAR)
            val m = now.get(Calendar.MONTH) + 1
            val safeOleh = oleh.trim().ifBlank { "Pemilik" }.take(80)

            val sampleTrx = listOf(
                listOf(1, "Masuk", "Modal / Setoran Pemilik", "Setoran modal awal usaha dari pemilik", "Transfer Bank", 5_000_000L),
                listOf(1, "Keluar", "Sewa Tempat", "Sewa kios bulan berjalan", "Transfer Bank", 1_500_000L),
                listOf(2, "Masuk", "Penjualan Produk", "Penjualan tunai harian - 18 transaksi", "Tunai", 1_250_000L),
                listOf(2, "Keluar", "Pembelian Barang / Stok", "Belanja stok ke supplier A (nota #1187)", "Tunai", 800_000L),
                listOf(3, "Masuk", "Penjualan Produk", "Penjualan via marketplace (settlement)", "E-Wallet (QRIS/OVO/Gopay)", 940_000L),
                listOf(4, "Keluar", "Listrik, Air & Internet", "Bayar token listrik + wifi bulanan", "E-Wallet (QRIS/OVO/Gopay)", 385_000L),
                listOf(5, "Masuk", "Penjualan Jasa", "Jasa custom design 3 klien", "Transfer Bank", 750_000L),
                listOf(5, "Keluar", "Transportasi & BBM", "Ongkos kirim + BBM antar pesanan", "Tunai", 120_000L),
                listOf(8, "Keluar", "Gaji & Upah", "Gaji 1 karyawan paruh waktu (minggu ke-2)", "Transfer Bank", 600_000L),
                listOf(10, "Masuk", "Penjualan Produk", "Penjualan grosir ke Toko Melati (nota #0021)", "Transfer Bank", 2_150_000L),
                listOf(15, "Keluar", "Pemasaran / Iklan", "Iklan media sosial 2 minggu", "Kartu Debit", 350_000L),
                listOf(18, "Keluar", "Bahan Baku", "Pembelian kain & aksesoris produksi", "Tunai", 920_000L),
                listOf(20, "Masuk", "Penjualan Produk", "Penjualan tunai mingguan", "Tunai", 1_680_000L),
                listOf(22, "Keluar", "Prive / Ambilan Pemilik", "Ambilan pribadi pemilik", "Tunai", 500_000L)
            )

            val batch = db.batch()
            val baseTs = System.currentTimeMillis()
            sampleTrx.forEachIndexed { idx, row ->
                val day = (row[0] as Int).coerceAtMost(now.getActualMaximum(Calendar.DAY_OF_MONTH))
                val iso = "%04d-%02d-%02d".format(y, m, day)
                val ref = userDoc(uid).collection("transactions").document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "tanggal" to iso,
                        "jenis" to (row[1] as String),
                        "kategori" to (row[2] as String),
                        "keterangan" to (row[3] as String),
                        "metode" to (row[4] as String),
                        "nominal" to (row[5] as Long),
                        "oleh" to safeOleh,
                        "clientTs" to (baseTs + idx),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            data class SampleHp(
                val tipe: String,
                val pihak: String,
                val ket: String,
                val dayStart: Int,
                val dayOffsetDue: Int,
                val nominal: Long,
                val pays: List<Triple<Int, Long, String>>
            )

            val sampleHp = listOf(
                SampleHp("Piutang", "Toko Melati", "Penjualan grosir 100 pcs tempo 30 hari (nota #0021)", 10, 40, 3_500_000L, listOf(Triple(25, 1_500_000L, "DP 1"))),
                SampleHp("Piutang", "CV Sinar Jaya", "Penjualan seragam kantor tempo 14 hari", 12, -3, 2_200_000L, emptyList()),
                SampleHp("Piutang", "Ibu Rina", "Kasbon pelanggan setia", 5, 20, 450_000L, listOf(Triple(18, 450_000L, "Lunas tunai"))),
                SampleHp("Hutang", "Supplier Kain ABC", "Pembelian bahan baku tempo 30 hari", 8, 38, 4_100_000L, listOf(Triple(20, 2_000_000L, "Cicilan 1"))),
                SampleHp("Hutang", "Koperasi Sejahtera", "Pinjaman modal usaha, cicilan bulanan", 1, 25, 6_000_000L, listOf(Triple(15, 1_000_000L, "Angsuran ke-1")))
            )

            sampleHp.forEach { item ->
                val baseCal = Calendar.getInstance().apply {
                    clear()
                    set(y, m - 1, item.dayStart)
                }
                val dueCal = (baseCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, item.dayOffsetDue - item.dayStart) }
                val debtRef = userDoc(uid).collection("debts").document()
                batch.set(
                    debtRef,
                    mapOf(
                        "userId" to uid,
                        "tipe" to item.tipe,
                        "pihak" to item.pihak,
                        "tanggal" to FinancialCalculator.calendarToIso(baseCal),
                        "tempo" to FinancialCalculator.calendarToIso(dueCal),
                        "nominal" to item.nominal,
                        "keterangan" to item.ket,
                        "oleh" to safeOleh,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                item.pays.forEach { (pDay, pNom, pCat) ->
                    val pCal = Calendar.getInstance().apply {
                        clear()
                        set(y, m - 1, pDay.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
                    }
                    val payRef = userDoc(uid).collection("debt_payments").document()
                    batch.set(
                        payRef,
                        mapOf(
                            "userId" to uid,
                            "debtId" to debtRef.id,
                            "tanggal" to FinancialCalculator.calendarToIso(pCal),
                            "nominal" to pNom,
                            "catatan" to pCat,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            if (currentSettings.saldoAwal == 0L || currentSettings.namaUsaha.isBlank()) {
                batch.update(
                    userDoc(uid),
                    mapOf(
                        "namaUsaha" to currentSettings.namaUsaha.ifBlank { "Usaha Saya" },
                        "saldoAwal" to (if (currentSettings.saldoAwal == 0L) 1_000_000L else currentSettings.saldoAwal),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            addLogToBatch(batch, uid, safeOleh, "Memuat data contoh (14 transaksi + 5 hutang/piutang)")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun importTransactions(
        userId: String,
        items: List<FinancialTransaction>,
        oleh: String
    ): Result<Int> {
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeOleh = oleh.trim().ifBlank { "Pemilik" }.take(80)
            var count = 0
            val chunks = items.chunked(400)
            val baseTs = System.currentTimeMillis()
            chunks.forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { t ->
                    if (t.nominal > 0L && t.tanggal.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) {
                        val ref = userDoc(uid).collection("transactions").document()
                        batch.set(
                            ref,
                            mapOf(
                                "userId" to uid,
                                "tanggal" to t.tanggal,
                                "jenis" to (if (t.jenis == "Keluar") "Keluar" else "Masuk"),
                                "kategori" to t.kategori.ifBlank { "Biaya Lain-lain" }.take(80),
                                "keterangan" to t.keterangan.ifBlank { "-" }.take(300),
                                "metode" to t.metode.ifBlank { "Tunai" }.take(60),
                                "nominal" to t.nominal.coerceAtMost(1_000_000_000_000L),
                                "oleh" to (t.oleh.ifBlank { safeOleh }).take(80),
                                "clientTs" to (baseTs + count),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        count++
                    }
                }
                batch.commit().await()
            }
            if (count > 0) {
                val logBatch = db.batch()
                addLogToBatch(logBatch, uid, safeOleh, "Impor data: $count transaksi ditambahkan")
                logBatch.commit().await()
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllFinancialData(userId: String, oleh: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val collections = listOf("transactions", "debts", "debt_payments", "period_notes")
            val refsToDelete = mutableListOf<com.google.firebase.firestore.DocumentReference>()
            for (col in collections) {
                val snap = userDoc(uid).collection(col).get().await()
                snap.documents.forEach { refsToDelete.add(it.reference) }
            }
            refsToDelete.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            val resetBatch = db.batch()
            resetBatch.update(
                userDoc(uid),
                mapOf(
                    "saldoAwal" to 0L,
                    "catatanUmum" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            addLogToBatch(resetBatch, uid, oleh, "Menghapus seluruh data transaksi, hutang-piutang, dan catatan")
            resetBatch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun addLogToBatch(
        batch: com.google.firebase.firestore.WriteBatch,
        uid: String,
        actor: String,
        aksi: String
    ) {
        val logRef = userDoc(uid).collection("activity_logs").document()
        batch.set(
            logRef,
            mapOf(
                "userId" to uid,
                "actor" to actor.trim().ifBlank { "Pemilik" }.take(80),
                "aksi" to aksi.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
    }
}
