package com.inventory.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Port dari db_manager.py. Skema SQLite dan aturan bisnis identik dengan versi desktop.
 * Semua operasi tulis berjalan dalam satu transaksi: jika gagal, tidak ada data yang berubah.
 */
class InventoryDb(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    companion object {
        const val DB_NAME = "inventory.db"
        const val DB_VERSION = 2
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS stok (" +
                "kode_brg TEXT PRIMARY KEY, " +
                "nama_brg TEXT NOT NULL, " +
                "satuan TEXT NOT NULL, " +
                "jml_stok INTEGER NOT NULL DEFAULT 0 CHECK (jml_stok >= 0), " +
                "harga INTEGER NOT NULL DEFAULT 0 CHECK (harga >= 0))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS t_jual (" +
                "kd_trans TEXT PRIMARY KEY, " +
                "tgl_trans TEXT NOT NULL, " +
                "kode_brg TEXT NOT NULL, " +
                "jml_jual INTEGER NOT NULL, " +
                "harga_jual INTEGER NOT NULL DEFAULT 0, " +
                "FOREIGN KEY (kode_brg) REFERENCES stok(kode_brg))"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            // v2: harga barang + harga saat transaksi (data lama dipertahankan)
            db.execSQL("ALTER TABLE stok ADD COLUMN harga INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE t_jual ADD COLUMN harga_jual INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                "UPDATE t_jual SET harga_jual = " +
                    "(SELECT harga FROM stok WHERE stok.kode_brg = t_jual.kode_brg)"
            )
        }
    }

    // ------------------------------------------------------------------
    // QUERY
    // ------------------------------------------------------------------
    fun getBarang(): List<Barang> {
        val list = mutableListOf<Barang>()
        readableDatabase.rawQuery(
            "SELECT kode_brg, nama_brg, satuan, jml_stok, harga FROM stok ORDER BY kode_brg", null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(Barang(c.getString(0), c.getString(1), c.getString(2), c.getInt(3), c.getLong(4)))
            }
        }
        return list
    }

    fun getPenjualan(): List<Penjualan> {
        val list = mutableListOf<Penjualan>()
        readableDatabase.rawQuery(
            "SELECT tj.kd_trans, tj.tgl_trans, tj.kode_brg, s.nama_brg, tj.jml_jual, tj.harga_jual " +
                "FROM t_jual tj JOIN stok s ON tj.kode_brg = s.kode_brg " +
                "ORDER BY tj.kd_trans", null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    Penjualan(
                        c.getString(0), c.getString(1), c.getString(2),
                        c.getString(3), c.getInt(4), c.getLong(5)
                    )
                )
            }
        }
        return list
    }

    // ------------------------------------------------------------------
    // HELPER
    // ------------------------------------------------------------------
    private fun <T> transaction(block: (SQLiteDatabase) -> T): T {
        val d = writableDatabase
        d.beginTransaction()
        try {
            val result = block(d)
            d.setTransactionSuccessful()
            return result
        } finally {
            d.endTransaction() // tanpa setTransactionSuccessful -> otomatis ROLLBACK
        }
    }

    private fun stokOf(d: SQLiteDatabase, kode: String): Int? =
        d.rawQuery("SELECT jml_stok FROM stok WHERE kode_brg = ?", arrayOf(kode)).use { c ->
            if (c.moveToFirst()) c.getInt(0) else null
        }

    private class Item(val stok: Int, val harga: Long)

    private fun itemOf(d: SQLiteDatabase, kode: String): Item? =
        d.rawQuery("SELECT jml_stok, harga FROM stok WHERE kode_brg = ?", arrayOf(kode)).use { c ->
            if (c.moveToFirst()) Item(c.getInt(0), c.getLong(1)) else null
        }

    private fun exists(d: SQLiteDatabase, sql: String, arg: String): Boolean =
        d.rawQuery(sql, arrayOf(arg)).use { c -> c.moveToFirst() }

    // ------------------------------------------------------------------
    // MASTER BARANG
    // ------------------------------------------------------------------
    fun tambahBarang(kode: String, nama: String, satuan: String, stok: Int, harga: Long) = transaction { d ->
        if (kode.isEmpty() || nama.isEmpty() || satuan.isEmpty()) {
            throw DbError("Error: Semua field barang wajib diisi!")
        }
        if (stok < 0) throw DbError("Error: Jumlah stok awal tidak boleh negatif!")
        if (harga < 0) throw DbError("Error: Harga tidak boleh negatif!")
        if (exists(d, "SELECT 1 FROM stok WHERE kode_brg = ?", kode)) {
            throw DbError("Error: Kode barang sudah terdaftar!")
        }
        d.execSQL(
            "INSERT INTO stok (kode_brg, nama_brg, satuan, jml_stok, harga) VALUES (?, ?, ?, ?, ?)",
            arrayOf<Any>(kode, nama, satuan, stok, harga)
        )
    }

    fun updateBarang(kode: String, nama: String, satuan: String, stok: Int, harga: Long) = transaction { d ->
        if (kode.isEmpty() || nama.isEmpty() || satuan.isEmpty()) {
            throw DbError("Error: Semua field barang wajib diisi!")
        }
        if (stok < 0) throw DbError("Error: Jumlah stok tidak boleh negatif!")
        if (harga < 0) throw DbError("Error: Harga tidak boleh negatif!")
        if (!exists(d, "SELECT 1 FROM stok WHERE kode_brg = ?", kode)) {
            throw DbError("Error: Kode barang tidak ditemukan!")
        }
        d.execSQL(
            "UPDATE stok SET nama_brg = ?, satuan = ?, jml_stok = ?, harga = ? WHERE kode_brg = ?",
            arrayOf<Any>(nama, satuan, stok, harga, kode)
        )
    }

    fun hapusBarang(kode: String) = transaction { d ->
        if (exists(d, "SELECT 1 FROM t_jual WHERE kode_brg = ?", kode)) {
            throw DbError("Error: Barang tidak dapat dihapus karena sudah memiliki riwayat transaksi penjualan!")
        }
        if (!exists(d, "SELECT 1 FROM stok WHERE kode_brg = ?", kode)) {
            throw DbError("Error: Kode barang tidak ditemukan!")
        }
        d.execSQL("DELETE FROM stok WHERE kode_brg = ?", arrayOf<Any>(kode))
    }

    // ------------------------------------------------------------------
    // PENJUALAN (stok otomatis berkurang / kembali)
    // ------------------------------------------------------------------
    fun tambahPenjualan(kdTrans: String, tgl: String, kode: String, jml: Int) = transaction { d ->
        if (kdTrans.isEmpty() || kode.isEmpty()) {
            throw DbError("Error: Semua field penjualan wajib diisi!")
        }
        if (jml <= 0) throw DbError("Error: Jumlah jual harus lebih dari 0!")
        if (exists(d, "SELECT 1 FROM t_jual WHERE kd_trans = ?", kdTrans)) {
            throw DbError("Error: Kode transaksi sudah terdaftar!")
        }
        val item = itemOf(d, kode)
            ?: throw DbError("Error: Kode barang tidak ditemukan di tabel stok!")
        if (item.stok < jml) {
            throw DbError("Error: Jumlah stok tidak mencukupi untuk melakukan transaksi!")
        }
        // Harga saat transaksi disimpan agar laporan lama tidak berubah jika harga barang diubah.
        d.execSQL(
            "INSERT INTO t_jual (kd_trans, tgl_trans, kode_brg, jml_jual, harga_jual) VALUES (?, ?, ?, ?, ?)",
            arrayOf<Any>(kdTrans, tgl, kode, jml, item.harga)
        )
        d.execSQL(
            "UPDATE stok SET jml_stok = jml_stok - ? WHERE kode_brg = ?",
            arrayOf<Any>(jml, kode)
        )
    }

    fun updatePenjualan(kdTrans: String, tgl: String, kode: String, jml: Int) = transaction { d ->
        if (kdTrans.isEmpty() || kode.isEmpty()) {
            throw DbError("Error: Semua field penjualan wajib diisi!")
        }
        if (jml <= 0) throw DbError("Error: Jumlah jual harus lebih dari 0!")

        var oldKode: String? = null
        var oldJml = 0
        var oldHarga = 0L
        d.rawQuery(
            "SELECT kode_brg, jml_jual, harga_jual FROM t_jual WHERE kd_trans = ?", arrayOf(kdTrans)
        ).use { c ->
            if (c.moveToFirst()) {
                oldKode = c.getString(0)
                oldJml = c.getInt(1)
                oldHarga = c.getLong(2)
            }
        }
        val oldK = oldKode ?: throw DbError("Error: Kode transaksi tidak ditemukan!")

        val hargaJual: Long
        if (oldK == kode) {
            // Barang sama, hanya jumlah yang berubah
            val stok = stokOf(d, kode)
            if (stok == null || stok + oldJml < jml) {
                throw DbError("Error: Perubahan jumlah penjualan melebihi stok yang tersedia!")
            }
            d.execSQL(
                "UPDATE stok SET jml_stok = jml_stok + ? - ? WHERE kode_brg = ?",
                arrayOf<Any>(oldJml, jml, kode)
            )
            hargaJual = oldHarga // barang sama: harga transaksi lama dipertahankan
        } else {
            // Barang diganti: kembalikan stok lama, kurangi stok baru
            val itemBaru = itemOf(d, kode)
                ?: throw DbError("Error: Kode barang baru tidak ditemukan!")
            if (itemBaru.stok < jml) throw DbError("Error: Stok barang baru tidak mencukupi!")
            d.execSQL(
                "UPDATE stok SET jml_stok = jml_stok + ? WHERE kode_brg = ?",
                arrayOf<Any>(oldJml, oldK)
            )
            d.execSQL(
                "UPDATE stok SET jml_stok = jml_stok - ? WHERE kode_brg = ?",
                arrayOf<Any>(jml, kode)
            )
            hargaJual = itemBaru.harga // barang baru: pakai harga barang saat ini
        }
        d.execSQL(
            "UPDATE t_jual SET tgl_trans = ?, kode_brg = ?, jml_jual = ?, harga_jual = ? WHERE kd_trans = ?",
            arrayOf<Any>(tgl, kode, jml, hargaJual, kdTrans)
        )
    }

    fun hapusPenjualan(kdTrans: String) = transaction { d ->
        var oldKode: String? = null
        var oldJml = 0
        d.rawQuery(
            "SELECT kode_brg, jml_jual FROM t_jual WHERE kd_trans = ?", arrayOf(kdTrans)
        ).use { c ->
            if (c.moveToFirst()) {
                oldKode = c.getString(0)
                oldJml = c.getInt(1)
            }
        }
        val oldK = oldKode ?: throw DbError("Error: Kode transaksi tidak ditemukan!")
        // Stok dikembalikan saat transaksi dihapus
        d.execSQL(
            "UPDATE stok SET jml_stok = jml_stok + ? WHERE kode_brg = ?",
            arrayOf<Any>(oldJml, oldK)
        )
        d.execSQL("DELETE FROM t_jual WHERE kd_trans = ?", arrayOf<Any>(kdTrans))
    }
}
