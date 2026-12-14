package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class BusinessSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val namaUsaha: String = "",
    val saldoAwal: Long = 0L,
    val catatanUmum: String = "",
    val operatorName: String = "Pemilik",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FinancialTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tanggal: String = "",
    val jenis: String = "Masuk",
    val kategori: String = "",
    val keterangan: String = "",
    val metode: String = "Tunai",
    val nominal: Long = 0L,
    val oleh: String = "",
    val clientTs: Long = 0L,
    val hpId: String? = null,
    val bayarId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val masukAmount: Long get() = if (jenis == "Masuk") nominal else 0L
    val keluarAmount: Long get() = if (jenis == "Keluar") nominal else 0L
}

@Keep
@IgnoreExtraProperties
data class DebtReceivable(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tipe: String = "Piutang",
    val pihak: String = "",
    val tanggal: String = "",
    val tempo: String? = null,
    val nominal: Long = 0L,
    val keterangan: String = "",
    val oleh: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DebtPayment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val debtId: String = "",
    val tanggal: String = "",
    val nominal: Long = 0L,
    val catatan: String = "",
    val linkedTxId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CategoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nama: String = "",
    val jenis: String = "Masuk",
    val kelompok: String = "Pendapatan Usaha",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PeriodNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actor: String = "",
    val aksi: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object FinancialConstants {
    val KELOMPOK_MASUK = listOf("Pendapatan Usaha", "Pendapatan Lain", "Bukan Pendapatan")
    val KELOMPOK_KELUAR = listOf("HPP (Harga Pokok)", "Biaya Operasional", "Bukan Biaya")

    val METODE_BAYAR = listOf(
        "Tunai",
        "Transfer Bank",
        "E-Wallet (QRIS/OVO/Gopay)",
        "Kartu Debit",
        "Kartu Kredit",
        "Lainnya"
    )

    val DEFAULT_KATEGORI_MASUK = listOf(
        "Penjualan Produk" to "Pendapatan Usaha",
        "Penjualan Jasa" to "Pendapatan Usaha",
        "Pendapatan Lain-lain" to "Pendapatan Lain",
        "Modal / Setoran Pemilik" to "Bukan Pendapatan",
        "Pinjaman Diterima" to "Bukan Pendapatan",
        "Bunga Bank" to "Pendapatan Lain",
        "Pengembalian Dana / Refund" to "Pendapatan Lain",
        "Penjualan Aset" to "Bukan Pendapatan",
        "Hibah / Bonus" to "Pendapatan Lain",
        "Pelunasan Piutang" to "Pendapatan Usaha"
    )

    val DEFAULT_KATEGORI_KELUAR = listOf(
        "Pembelian Barang / Stok" to "HPP (Harga Pokok)",
        "Bahan Baku" to "HPP (Harga Pokok)",
        "Gaji & Upah" to "Biaya Operasional",
        "Sewa Tempat" to "Biaya Operasional",
        "Listrik, Air & Internet" to "Biaya Operasional",
        "Transportasi & BBM" to "Biaya Operasional",
        "Pemasaran / Iklan" to "Biaya Operasional",
        "Perlengkapan Kantor (ATK)" to "Biaya Operasional",
        "Perawatan & Perbaikan" to "Biaya Operasional",
        "Biaya Admin Bank" to "Biaya Operasional",
        "Pajak & Retribusi" to "Biaya Operasional",
        "Angsuran Pinjaman" to "Bukan Biaya",
        "Konsumsi / Rumah Tangga" to "Biaya Operasional",
        "Pembelian Aset / Peralatan" to "Bukan Biaya",
        "Prive / Ambilan Pemilik" to "Bukan Biaya",
        "Biaya Lain-lain" to "Biaya Operasional",
        "Pembayaran Hutang" to "HPP (Harga Pokok)"
    )

    val BULAN_INDONESIA = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    val HARI_INDONESIA = listOf(
        "Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu"
    )
}
