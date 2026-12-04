package com.inventory.app

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.inventory.app.data.Barang
import com.inventory.app.data.DbError
import com.inventory.app.data.InventoryDb
import com.inventory.app.data.Penjualan

/** Nama yang tampil di tanda tangan laporan PDF (aplikasi single-user). */
const val DEFAULT_USER = "Admin"

class InventoryViewModel(app: Application) : AndroidViewModel(app) {

    private val db = InventoryDb(app)

    var barang by mutableStateOf<List<Barang>>(emptyList())
        private set
    var penjualan by mutableStateOf<List<Penjualan>>(emptyList())
        private set

    init {
        refresh()
    }

    fun refresh() {
        barang = db.getBarang()
        penjualan = db.getPenjualan()
    }

    /** Menjalankan operasi DB; mengembalikan pesan error, atau null jika sukses. */
    private fun op(block: () -> Unit): String? {
        return try {
            block()
            refresh()
            null
        } catch (e: DbError) {
            e.message ?: "Terjadi kesalahan."
        } catch (e: SQLiteException) {
            "Database Error: ${e.message}"
        }
    }

    fun tambahBarang(kode: String, nama: String, satuan: String, stok: Int, harga: Long): String? =
        op { db.tambahBarang(kode, nama, satuan, stok, harga) }

    fun updateBarang(kode: String, nama: String, satuan: String, stok: Int, harga: Long): String? =
        op { db.updateBarang(kode, nama, satuan, stok, harga) }

    fun hapusBarang(kode: String): String? = op { db.hapusBarang(kode) }

    fun tambahPenjualan(kdTrans: String, tgl: String, kode: String, jml: Int): String? =
        op { db.tambahPenjualan(kdTrans, tgl, kode, jml) }

    fun updatePenjualan(kdTrans: String, tgl: String, kode: String, jml: Int): String? =
        op { db.updatePenjualan(kdTrans, tgl, kode, jml) }

    fun hapusPenjualan(kdTrans: String): String? = op { db.hapusPenjualan(kdTrans) }

    override fun onCleared() {
        db.close()
        super.onCleared()
    }
}
