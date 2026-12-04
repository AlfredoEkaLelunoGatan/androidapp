package com.inventory.app.report

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.inventory.app.data.Barang
import com.inventory.app.data.Penjualan
import com.inventory.app.data.rupiah
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Pembuat laporan PDF (pengganti fpdf2) memakai android.graphics.pdf.PdfDocument bawaan Android. */
object PdfReport {

    private enum class Align { L, C, R }

    private const val PAGE_W = 595 // A4 @72dpi
    private const val PAGE_H = 842
    private const val MARGIN = 40f
    private const val ROW_H = 22f
    private const val TABLE_TOP = 100f
    private const val CONTENT_BOTTOM = 790f

    private val STEEL = Color.rgb(26, 82, 118)
    private val ZEBRA = Color.rgb(240, 244, 248)

    fun barang(rows: List<Barang>, user: String, out: OutputStream) {
        val total = rows.sumOf { it.stok }
        val nilai: Long = rows.sumOf { it.stok.toLong() * it.harga }
        render(
            title = "LAPORAN DATA STOK BARANG",
            headers = listOf("Kode Barang", "Nama Barang", "Satuan", "Harga Satuan", "Stok"),
            weights = listOf(28f, 62f, 24f, 40f, 24f),
            aligns = listOf(Align.C, Align.L, Align.C, Align.R, Align.R),
            rows = rows.map {
                listOf(it.kode, it.nama, it.satuan, rupiah(it.harga), it.stok.toString())
            },
            summaries = listOf(
                "Total Seluruh Stok (${rows.size} jenis barang)" to total.toString(),
                "Total Nilai Persediaan" to rupiah(nilai)
            ),
            signRole = "Petugas Inventori,",
            signName = user,
            out = out
        )
    }

    fun penjualan(rows: List<Penjualan>, user: String, out: OutputStream) {
        val total = rows.sumOf { it.jml }
        val nilai: Long = rows.sumOf { it.total }
        render(
            title = "LAPORAN DATA TRANSAKSI PENJUALAN",
            headers = listOf("Kode Trans", "Tanggal", "Kode Brg", "Nama Barang", "Harga", "Qty", "Total"),
            weights = listOf(26f, 27f, 22f, 45f, 29f, 13f, 33f),
            aligns = listOf(Align.C, Align.C, Align.C, Align.L, Align.R, Align.R, Align.R),
            rows = rows.map {
                listOf(
                    it.kdTrans, it.tgl, it.kode, it.namaBarang,
                    rupiah(it.harga), it.jml.toString(), rupiah(it.total)
                )
            },
            summaries = listOf(
                "Total Seluruh Qty Terjual (${rows.size} transaksi)" to total.toString(),
                "Total Nilai Penjualan" to rupiah(nilai)
            ),
            signRole = "Petugas Penjualan,",
            signName = user,
            out = out
        )
    }

    // ------------------------------------------------------------------
    // DRAWING HELPERS
    // ------------------------------------------------------------------
    private fun paint(
        size: Float,
        bold: Boolean = false,
        italic: Boolean = false,
        textColor: Int = Color.BLACK,
        underline: Boolean = false
    ): Paint {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.textSize = size
        p.color = textColor
        p.isUnderlineText = underline
        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        p.typeface = Typeface.create(Typeface.SANS_SERIF, style)
        return p
    }

    private fun fit(text: String, p: Paint, maxW: Float): String {
        if (p.measureText(text) <= maxW) return text
        val ellipsis = "\u2026"
        val count = p.breakText(text, true, maxW - p.measureText(ellipsis), null)
        return text.substring(0, count) + ellipsis
    }

    private fun drawCell(
        c: Canvas, x: Float, y: Float, w: Float,
        text: String, align: Align, textPaint: Paint, fillColor: Int?
    ) {
        if (fillColor != null) {
            val fillPaint = Paint()
            fillPaint.style = Paint.Style.FILL
            fillPaint.color = fillColor
            c.drawRect(x, y, x + w, y + ROW_H, fillPaint)
        }
        val border = Paint()
        border.style = Paint.Style.STROKE
        border.strokeWidth = 0.6f
        border.color = Color.BLACK
        c.drawRect(x, y, x + w, y + ROW_H, border)

        val pad = 4f
        val t = fit(text, textPaint, w - 2 * pad)
        val tw = textPaint.measureText(t)
        val tx = when (align) {
            Align.L -> x + pad
            Align.C -> x + (w - tw) / 2f
            Align.R -> x + w - pad - tw
        }
        val ty = y + ROW_H / 2f + textPaint.textSize * 0.35f
        c.drawText(t, tx, ty, textPaint)
    }

    private fun drawRow(
        c: Canvas, y: Float, widths: List<Float>, texts: List<String>,
        aligns: List<Align>, p: Paint, fillColor: Int?
    ) {
        var x = MARGIN
        for (i in widths.indices) {
            drawCell(c, x, y, widths[i], texts[i], aligns[i], p, fillColor)
            x += widths[i]
        }
    }

    private fun drawCentered(c: Canvas, text: String, centerX: Float, y: Float, p: Paint) {
        c.drawText(text, centerX - p.measureText(text) / 2f, y, p)
    }

    // ------------------------------------------------------------------
    // RENDER
    // ------------------------------------------------------------------
    private fun render(
        title: String,
        headers: List<String>,
        weights: List<Float>,
        aligns: List<Align>,
        rows: List<List<String>>,
        summaries: List<Pair<String, String>>,
        signRole: String,
        signName: String,
        out: OutputStream
    ) {
        val usable = PAGE_W - 2 * MARGIN
        val weightSum = weights.sum()
        val widths = weights.map { it / weightSum * usable }

        val headPaint = paint(10f, bold = true, textColor = Color.WHITE)
        val bodyPaint = paint(10f)
        val boldPaint = paint(10f, bold = true)
        val signPaint = paint(10f)
        val signNamePaint = paint(10f, bold = true, underline = true)

        // Susun dulu semua halaman agar jumlah halaman total diketahui untuk footer.
        val pages = mutableListOf<MutableList<(Canvas) -> Unit>>()
        var ops = mutableListOf<(Canvas) -> Unit>()
        var y = TABLE_TOP

        fun newPage(withTableHeader: Boolean) {
            ops = mutableListOf()
            pages.add(ops)
            y = TABLE_TOP
            if (withTableHeader) {
                val yy = y
                ops.add { c -> drawRow(c, yy, widths, headers, aligns, headPaint, STEEL) }
                y += ROW_H
            }
        }

        newPage(true)

        rows.forEachIndexed { index, row ->
            if (y + ROW_H > CONTENT_BOTTOM) newPage(true)
            val yy = y
            val fill = if (index % 2 == 1) ZEBRA else Color.WHITE
            ops.add { c -> drawRow(c, yy, widths, row, aligns, bodyPaint, fill) }
            y += ROW_H
        }

        // Baris ringkasan: nilai menempati dua kolom terakhir agar muat untuk angka rupiah besar
        for ((label, value) in summaries) {
            if (y + ROW_H > CONTENT_BOTTOM) newPage(true)
            val yy = y
            val valueW = widths[widths.size - 2] + widths[widths.size - 1]
            val labelW = usable - valueW
            ops.add { c ->
                drawCell(c, MARGIN, yy, labelW, label, Align.R, boldPaint, null)
                drawCell(c, MARGIN + labelW, yy, valueW, value, Align.R, boldPaint, null)
            }
            y += ROW_H
        }

        // Tanda tangan
        if (y + 110f > CONTENT_BOTTOM) newPage(false)
        run {
            val sigW = usable * 0.32f
            val centerX = MARGIN + usable - sigW / 2f
            val roleY = y + 32f
            val nameY = roleY + 58f
            ops.add { c ->
                drawCentered(c, signRole, centerX, roleY, signPaint)
                drawCentered(c, signName.uppercase(), centerX, nameY, signNamePaint)
            }
        }

        val printedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
        val titlePaint = paint(18f, bold = true, textColor = STEEL)
        val datePaint = paint(9f, italic = true, textColor = Color.rgb(100, 100, 100))
        val footerPaint = paint(8f, italic = true, textColor = Color.rgb(150, 150, 150))
        val linePaint = Paint()
        linePaint.color = STEEL
        linePaint.strokeWidth = 1.5f
        val midX = PAGE_W / 2f

        val doc = PdfDocument()
        try {
            pages.forEachIndexed { index, pageOps ->
                val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, index + 1).create())
                val c = page.canvas

                // Header
                drawCentered(c, title, midX, 50f, titlePaint)
                drawCentered(c, "Dicetak pada: $printedAt", midX, 68f, datePaint)
                c.drawLine(MARGIN, 82f, PAGE_W - MARGIN, 82f, linePaint)

                for (op in pageOps) op(c)

                // Footer
                drawCentered(
                    c,
                    "Halaman ${index + 1} dari ${pages.size} | Aplikasi Inventory System",
                    midX, PAGE_H - 30f, footerPaint
                )
                doc.finishPage(page)
            }
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }
}
