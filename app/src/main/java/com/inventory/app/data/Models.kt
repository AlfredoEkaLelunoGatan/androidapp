package com.inventory.app.data

data class Barang(
    val kode: String,
    val nama: String,
    val satuan: String,
    val stok: Int,
    val harga: Long
)

data class Penjualan(
    val kdTrans: String,
    val tgl: String,
    val kode: String,
    val namaBarang: String,
    val jml: Int,
    val harga: Long
) {
    val total: Long get() = harga * jml
}

/** Error validasi/bisnis (pesan ditampilkan langsung ke user). */
class DbError(message: String) : Exception(message)
