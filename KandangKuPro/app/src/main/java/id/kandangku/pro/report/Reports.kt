package id.kandangku.pro.report

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import id.kandangku.pro.data.Snapshot
import id.kandangku.pro.domain.Rules
import java.io.OutputStream

data class Report(val title: String, val header: List<String>, val rows: List<List<String>>, val summary: List<String> = emptyList())

object Reports {
    val TYPES = listOf("Populasi", "Bobot", "Reproduksi", "Kesehatan", "Pakan", "Keuangan")

    fun build(type: String, s: Snapshot, from: String, to: String, cattleId: Long?): Report {
        fun ok(date: String, id: Long?) = Rules.inRange(date, from, to) && (cattleId == null || id == cattleId)
        fun name(id: Long?) = s.cattleName(id)
        return when (type) {
            "Populasi" -> {
                val list = s.cattle.filter { cattleId == null || it.id == cattleId }
                Report("Daftar Populasi", listOf("Kode", "Nama", "Jenis", "Kelamin", "Status"),
                    list.map { listOf(it.code, it.name, it.breed, it.sex, if (it.archived) "${it.status} (arsip)" else it.status) },
                    listOf("Jumlah: ${list.size} ekor"))
            }
            "Bobot" -> Report("Riwayat Bobot", listOf("Tanggal", "Sapi", "Bobot kg", "Kondisi"),
                s.weights.filter { ok(it.date, it.cattleId) }
                    .map { listOf(it.date, name(it.cattleId), Rules.number(it.weightKg), it.bodyCondition) })
            "Reproduksi" -> Report("Riwayat Reproduksi", listOf("Tanggal", "Sapi", "Kegiatan", "Keterangan"),
                (s.heats.filter { ok(it.date, it.cattleId) }.map { listOf(it.date, name(it.cattleId), "Birahi", it.signs) } +
                    s.breedings.filter { ok(it.date, it.cattleId) }.map { listOf(it.date, name(it.cattleId), it.method, "${it.bullOrSemen} ${it.result}".trim()) } +
                    s.pregnancies.filter { ok(it.examDate.ifBlank { it.referenceDate }, it.cattleId) }
                        .map { listOf(it.examDate.ifBlank { it.referenceDate }, name(it.cattleId), "Kebuntingan", "${it.result}; perkiraan lahir ${it.estimatedDueDate}") } +
                    s.births.filter { ok(it.date, it.motherCattleId) }.map { listOf(it.date, name(it.motherCattleId), "Kelahiran", "${it.calfCode} ${it.calfSex}".trim()) }
                    ).sortedByDescending { it[0] })
            "Kesehatan" -> Report("Riwayat Kesehatan", listOf("Tanggal", "Sapi", "Catatan", "Tindakan/obat"),
                (s.healths.filter { ok(it.date, it.cattleId) }
                    .map { listOf(it.date, name(it.cattleId), it.complaint, "${it.action} ${it.medicine} ${it.doseInstruction}".trim()) } +
                    s.vaccinations.filter { ok(it.date, it.cattleId) }.map { listOf(it.date, name(it.cattleId), it.kind, it.vaccineName) }
                    ).sortedByDescending { it[0] },
                listOf("Catatan ini bukan pengganti pemeriksaan dokter hewan."))
            "Pakan" -> Report("Pemakaian Pakan", listOf("Tanggal", "Pakan", "Jumlah", "Sapi"),
                s.feedLogs.filter { ok(it.date, it.cattleId) }.map { log ->
                    listOf(log.date, s.feedTypes.firstOrNull { it.id == log.feedTypeId }?.name ?: "-",
                        "${Rules.number(log.quantity)} ${log.unit}", name(log.cattleId))
                },
                s.feedStocks.map { st -> "Stok ${s.feedTypes.firstOrNull { it.id == st.feedTypeId }?.name}: ${Rules.number(st.quantity)} ${st.unit}" })
            else -> {
                val list = s.txns.filter { ok(it.date, it.cattleId) }
                val income = list.filter { it.type == "Pemasukan" }.sumOf { it.amountRupiah }
                val expense = list.filter { it.type == "Pengeluaran" }.sumOf { it.amountRupiah }
                Report("Laporan Keuangan", listOf("Tanggal", "Jenis", "Kategori", "Nominal", "Catatan"),
                    list.map { listOf(it.date, it.type, it.category, it.amountRupiah.toString(), it.description) },
                    listOf("Pemasukan: ${Rules.rupiah(income)}", "Pengeluaran: ${Rules.rupiah(expense)}",
                        "Saldo / laba-rugi periode: ${Rules.rupiah(income - expense)}"))
            }
        }
    }

    fun writeCsv(r: Report, out: OutputStream) {
        out.write(("\uFEFF" + Rules.csv(listOf(r.header) + r.rows)).toByteArray(Charsets.UTF_8))
    }

    /** PDF A4; teks panjang dibungkus di dalam kolomnya. */
    fun writePdf(r: Report, farm: String, period: String, out: OutputStream) {
        val width = 595
        val height = 842
        val margin = 32f
        val doc = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f }
        var number = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun newPage() {
            page?.let { doc.finishPage(it) }
            page = doc.startPage(PdfDocument.PageInfo.Builder(width, height, ++number).create())
            y = margin + 12
        }
        fun line(cells: List<String>, bold: Boolean = false, size: Float = 9f) {
            paint.textSize = size
            paint.isFakeBoldText = bold
            val column = (width - 2 * margin) / cells.size
            val wrapped = cells.map { cell ->
                val parts = mutableListOf<String>()
                var rest = cell.replace('\n', ' ')
                while (rest.isNotEmpty()) {
                    val n = paint.breakText(rest, true, column - 4, null).coerceAtLeast(1)
                    parts += rest.take(n)
                    rest = rest.drop(n)
                }
                parts
            }
            for (i in 0 until maxOf(1, wrapped.maxOf { it.size })) {
                if (y > height - margin) newPage()
                wrapped.forEachIndexed { c, parts -> parts.getOrNull(i)?.let { page!!.canvas.drawText(it, margin + c * column, y, paint) } }
                y += size + 4
            }
        }
        newPage()
        line(listOf(farm), true, 14f)
        line(listOf("${r.title} | $period"), true, 11f)
        y += 6
        r.summary.forEach { line(listOf(it)) }
        y += 6
        line(r.header, true)
        if (r.rows.isEmpty()) line(listOf("Tidak ada data.")) else r.rows.forEach { line(it) }
        page?.let { doc.finishPage(it) }
        doc.writeTo(out)
        doc.close()
    }
}
