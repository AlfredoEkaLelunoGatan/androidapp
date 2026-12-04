package com.inventory.app.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.inventory.app.DEFAULT_USER
import com.inventory.app.InventoryViewModel
import com.inventory.app.data.rupiah
import com.inventory.app.report.PdfReport
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class ReportType { BARANG, PENJUALAN }

@Composable
fun LaporanScreen(vm: InventoryViewModel, showMessage: (String) -> Unit) {
    val context: Context = LocalContext.current
    var pending by rememberSaveable { mutableStateOf<ReportType?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val type = pending
        pending = null
        if (uri != null && type != null) {
            val message = try {
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: throw java.io.IOException("Tidak dapat menulis ke lokasi yang dipilih.")
                stream.use { out ->
                    when (type) {
                        ReportType.BARANG -> PdfReport.barang(vm.barang, DEFAULT_USER, out)
                        ReportType.PENJUALAN -> PdfReport.penjualan(vm.penjualan, DEFAULT_USER, out)
                    }
                }
                "Laporan berhasil disimpan."
            } catch (e: Exception) {
                "Gagal mengekspor PDF: ${e.message}"
            }
            showMessage(message)
        }
    }

    val stamp = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
    val totalStok = vm.barang.sumOf { it.stok }
    val totalTerjual = vm.penjualan.sumOf { it.jml }
    val nilaiStok: Long = vm.barang.sumOf { it.stok.toLong() * it.harga }
    val totalPenjualan: Long = vm.penjualan.sumOf { it.total }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // ---------------- Laporan Data Barang ----------------
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Laporan Data Barang (Stok)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Total Jenis Barang: ${vm.barang.size} | Total Seluruh Stok: $totalStok\nTotal Nilai Persediaan: ${rupiah(nilaiStok)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(onClick = {
                        if (vm.barang.isEmpty()) {
                            showMessage("Tidak ada data barang untuk dicetak.")
                        } else {
                            pending = ReportType.BARANG
                            launcher.launch("laporan_barang_$stamp.pdf")
                        }
                    }) { Text("Ekspor PDF") }
                }
            }
        }
        items(vm.barang, key = { "b_" + it.kode }) { b ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${b.kode} - ${b.nama}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text("${b.stok} ${b.satuan} @ ${rupiah(b.harga)}", style = MaterialTheme.typography.bodyMedium)
            }
        }

        // ---------------- Laporan Transaksi Penjualan ----------------
        item {
            Card(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Laporan Transaksi Penjualan", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Total Transaksi: ${vm.penjualan.size} | Total Barang Terjual: $totalTerjual\nTotal Nilai Penjualan: ${rupiah(totalPenjualan)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(onClick = {
                        if (vm.penjualan.isEmpty()) {
                            showMessage("Tidak ada data penjualan untuk dicetak.")
                        } else {
                            pending = ReportType.PENJUALAN
                            launcher.launch("laporan_penjualan_$stamp.pdf")
                        }
                    }) { Text("Ekspor PDF") }
                }
            }
        }
        items(vm.penjualan, key = { "p_" + it.kdTrans }) { p ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${p.kdTrans} (${p.tgl})", style = MaterialTheme.typography.bodyMedium)
                    Text("${p.kode} - ${p.namaBarang}", style = MaterialTheme.typography.bodySmall)
                }
                Text("${p.jml} x ${rupiah(p.harga)}", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
