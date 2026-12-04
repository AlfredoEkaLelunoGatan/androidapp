package com.inventory.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.inventory.app.InventoryViewModel
import com.inventory.app.data.Barang
import com.inventory.app.data.Penjualan
import com.inventory.app.data.rupiah
import java.time.LocalDate
import java.time.format.DateTimeParseException

@Composable
fun PenjualanScreen(vm: InventoryViewModel, showMessage: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Penjualan?>(null) }
    var deleteTarget by remember { mutableStateOf<Penjualan?>(null) }

    val all = vm.penjualan
    val q = query.trim()
    val filtered = if (q.isEmpty()) all else all.filter {
        it.kdTrans.contains(q, ignoreCase = true) ||
            it.kode.contains(q, ignoreCase = true) ||
            it.namaBarang.contains(q, ignoreCase = true)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Cari (Trans/Barang)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            )
            if (filtered.isEmpty()) {
                Text(
                    text = if (all.isEmpty()) "Belum ada transaksi. Tekan + untuk menambah." else "Transaksi tidak ditemukan.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.kdTrans }) { p ->
                        PenjualanCard(
                            p = p,
                            onEdit = {
                                editing = p
                                showForm = true
                            },
                            onDelete = { deleteTarget = p }
                        )
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = {
                editing = null
                showForm = true
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Text("+", style = MaterialTheme.typography.headlineMedium)
        }
    }

    if (showForm) {
        val target = editing
        PenjualanFormDialog(
            initial = target,
            barangList = vm.barang,
            onDismiss = { showForm = false },
            onSubmit = { kdTrans, tgl, kode, jml ->
                val err = if (target == null) {
                    vm.tambahPenjualan(kdTrans, tgl, kode, jml)
                } else {
                    vm.updatePenjualan(kdTrans, tgl, kode, jml)
                }
                if (err == null) {
                    showMessage(
                        if (target == null) "Transaksi $kdTrans berhasil disimpan."
                        else "Transaksi $kdTrans berhasil diperbarui."
                    )
                    showForm = false
                }
                err
            }
        )
    }

    deleteTarget?.let { p ->
        ConfirmDialog(
            title = "Konfirmasi Hapus",
            message = "Apakah Anda yakin ingin menghapus transaksi '${p.kdTrans}'? Stok barang akan bertambah kembali.",
            confirmText = "Hapus",
            onConfirm = {
                val err = vm.hapusPenjualan(p.kdTrans)
                showMessage(
                    if (err == null) "Transaksi penjualan berhasil dihapus. Stok barang telah dikembalikan."
                    else "Gagal menghapus transaksi: $err"
                )
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun PenjualanCard(p: Penjualan, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.kdTrans, style = MaterialTheme.typography.titleMedium)
                    Text(p.tgl, style = MaterialTheme.typography.bodySmall)
                    Text("${p.kode} - ${p.namaBarang}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${rupiah(p.harga)} x ${p.jml} = ${rupiah(p.total)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    "Qty: ${p.jml}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun PenjualanFormDialog(
    initial: Penjualan?,
    barangList: List<Barang>,
    onDismiss: () -> Unit,
    onSubmit: (kdTrans: String, tgl: String, kode: String, jml: Int) -> String?
) {
    var kdTrans by rememberSaveable { mutableStateOf(initial?.kdTrans ?: "") }
    var tgl by rememberSaveable { mutableStateOf(initial?.tgl ?: LocalDate.now().toString()) }
    var kodeBrg by rememberSaveable { mutableStateOf(initial?.kode ?: "") }
    var jml by rememberSaveable { mutableStateOf(initial?.jml?.toString() ?: "") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val selected = barangList.firstOrNull { it.kode == kodeBrg }
    val options = barangList.map { "${it.kode} - ${it.nama}" }
    val stokInfo = if (selected != null) "Stok Tersedia: ${selected.stok} ${selected.satuan}" else "Stok Tersedia: -"
    // Edit dengan barang yang sama memakai harga transaksi lama; selain itu harga barang saat ini.
    val hargaSatuan: Long? = when {
        initial != null && initial.kode == kodeBrg -> initial.harga
        else -> selected?.harga
    }
    val qtyInput = jml.trim().toIntOrNull() ?: 0
    val hargaInfo = if (hargaSatuan != null) {
        "Harga Satuan: ${rupiah(hargaSatuan)} | Total: ${rupiah(hargaSatuan * qtyInput)}"
    } else {
        "Harga Satuan: -"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Transaksi Penjualan" else "Edit Transaksi Penjualan") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = kdTrans,
                    onValueChange = { kdTrans = it },
                    label = { Text("Kode Transaksi") },
                    singleLine = true,
                    enabled = initial == null,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tgl,
                    onValueChange = { tgl = it },
                    label = { Text("Tanggal (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownField(
                    label = "Pilih Barang",
                    value = if (selected != null) "${selected.kode} - ${selected.nama}" else kodeBrg,
                    options = options,
                    onSelect = { kodeBrg = barangList[it].kode },
                    modifier = Modifier.fillMaxWidth()
                )
                if (barangList.isEmpty()) {
                    Text(
                        "Belum ada barang. Tambahkan dulu di menu Barang.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    stokInfo,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    hargaInfo,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge
                )
                OutlinedTextField(
                    value = jml,
                    onValueChange = { jml = it },
                    label = { Text("Jumlah Jual") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val kd = kdTrans.trim()
                val tg = tgl.trim()
                val kb = kodeBrg.trim()
                val js = jml.trim()
                if (kd.isEmpty() || tg.isEmpty() || kb.isEmpty() || js.isEmpty()) {
                    error = "Semua field transaksi wajib diisi!"
                    return@TextButton
                }
                try {
                    LocalDate.parse(tg)
                } catch (e: DateTimeParseException) {
                    error = "Format tanggal salah! Gunakan format YYYY-MM-DD (contoh: 2026-07-07)"
                    return@TextButton
                }
                val qty = js.toIntOrNull()
                if (qty == null) {
                    error = "Jumlah jual harus berupa angka bulat!"
                    return@TextButton
                }
                if (qty <= 0) {
                    error = "Jumlah jual harus lebih besar dari 0!"
                    return@TextButton
                }
                // Validasi awal stok (validasi akhir tetap di dalam transaksi database)
                var tersedia = barangList.firstOrNull { it.kode == kb }?.stok ?: 0
                if (initial != null && initial.kode == kb) {
                    tersedia += initial.jml // stok transaksi lama dikembalikan saat edit
                }
                if (qty > tersedia) {
                    error = "Tidak boleh menjual barang melebihi stok!\nStok Maksimal: $tersedia"
                    return@TextButton
                }
                error = onSubmit(kd, tg, kb, qty)
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
