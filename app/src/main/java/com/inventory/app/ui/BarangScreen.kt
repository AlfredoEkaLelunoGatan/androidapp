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
import com.inventory.app.data.rupiah

private val SATUAN_OPTIONS = listOf("Pcs", "Unit", "Box", "Pack", "Kg", "Meter")

@Composable
fun BarangScreen(vm: InventoryViewModel, showMessage: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Barang?>(null) }
    var deleteTarget by remember { mutableStateOf<Barang?>(null) }

    val all = vm.barang
    val q = query.trim()
    val filtered = if (q.isEmpty()) all else all.filter {
        it.kode.contains(q, ignoreCase = true) || it.nama.contains(q, ignoreCase = true)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Cari (Kode/Nama)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            )
            if (filtered.isEmpty()) {
                Text(
                    text = if (all.isEmpty()) "Belum ada data barang. Tekan + untuk menambah." else "Data tidak ditemukan.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.kode }) { b ->
                        BarangCard(
                            b = b,
                            onEdit = {
                                editing = b
                                showForm = true
                            },
                            onDelete = { deleteTarget = b }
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
        BarangFormDialog(
            initial = target,
            onDismiss = { showForm = false },
            onSubmit = { kode, nama, satuan, stok, harga ->
                val err = if (target == null) {
                    vm.tambahBarang(kode, nama, satuan, stok, harga)
                } else {
                    vm.updateBarang(kode, nama, satuan, stok, harga)
                }
                if (err == null) {
                    showMessage(
                        if (target == null) "Barang $kode berhasil ditambahkan."
                        else "Barang $kode berhasil diperbarui."
                    )
                    showForm = false
                }
                err
            }
        )
    }

    deleteTarget?.let { b ->
        ConfirmDialog(
            title = "Konfirmasi Hapus",
            message = "Apakah Anda yakin ingin menghapus barang '${b.kode}'?",
            confirmText = "Hapus",
            onConfirm = {
                val err = vm.hapusBarang(b.kode)
                showMessage(if (err == null) "Barang berhasil dihapus." else "Gagal menghapus barang: $err")
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun BarangCard(b: Barang, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(b.nama, style = MaterialTheme.typography.titleMedium)
                    Text("Kode: ${b.kode}", style = MaterialTheme.typography.bodySmall)
                    Text("Harga: ${rupiah(b.harga)}", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "${b.stok} ${b.satuan}",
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
private fun BarangFormDialog(
    initial: Barang?,
    onDismiss: () -> Unit,
    onSubmit: (kode: String, nama: String, satuan: String, stok: Int, harga: Long) -> String?
) {
    var kode by rememberSaveable { mutableStateOf(initial?.kode ?: "") }
    var nama by rememberSaveable { mutableStateOf(initial?.nama ?: "") }
    var satuan by rememberSaveable { mutableStateOf(initial?.satuan ?: "") }
    var stok by rememberSaveable { mutableStateOf(initial?.stok?.toString() ?: "") }
    var harga by rememberSaveable { mutableStateOf(initial?.harga?.toString() ?: "") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Barang" else "Edit Barang") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = kode,
                    onValueChange = { kode = it },
                    label = { Text("Kode Barang") },
                    singleLine = true,
                    enabled = initial == null,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it },
                    label = { Text("Nama Barang") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownField(
                    label = "Satuan",
                    value = satuan,
                    options = SATUAN_OPTIONS,
                    onSelect = { satuan = SATUAN_OPTIONS[it] },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = stok,
                    onValueChange = { stok = it },
                    label = { Text("Jumlah Stok") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = harga,
                    onValueChange = { harga = it },
                    label = { Text("Harga Satuan (Rp)") },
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
                val k = kode.trim()
                val n = nama.trim()
                val s = satuan.trim()
                val st = stok.trim()
                val hg = harga.trim()
                if (k.isEmpty() || n.isEmpty() || s.isEmpty() || st.isEmpty() || hg.isEmpty()) {
                    error = "Semua field wajib diisi!"
                    return@TextButton
                }
                val jml = st.toIntOrNull()
                if (jml == null) {
                    error = "Jumlah stok harus berupa angka bulat!"
                    return@TextButton
                }
                if (jml < 0) {
                    error = "Jumlah stok tidak boleh bernilai negatif!"
                    return@TextButton
                }
                val hrg = hg.toLongOrNull()
                if (hrg == null) {
                    error = "Harga harus berupa angka bulat (tanpa titik/koma)!"
                    return@TextButton
                }
                if (hrg < 0) {
                    error = "Harga tidak boleh bernilai negatif!"
                    return@TextButton
                }
                error = onSubmit(k, n, s, jml, hrg)
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
