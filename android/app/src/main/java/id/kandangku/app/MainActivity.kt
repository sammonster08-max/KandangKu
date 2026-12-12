package id.kandangku.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var db: KandangDatabase
    private lateinit var content: LinearLayout
    private var page = "Beranda"
    private val green = Color.rgb(22, 101, 52)
    private val cream = Color.rgb(246, 248, 243)
    private val labels = mapOf(
        "Sapi" to "Data Sapi",
        "Birahi" to "Birahi",
        "IB" to "Inseminasi Buatan",
        "Kebuntingan" to "Kebuntingan",
        "Kelahiran" to "Kelahiran",
        "Pertumbuhan" to "Pertumbuhan",
        "Kesehatan" to "Kesehatan",
        "Pakan" to "Pakan",
        "Keuangan" to "Keuangan",
        "Kalender" to "Kalender"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = KandangDatabase(this)
        ReminderScheduler.ensureChannel(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }
        buildShell()
        render()
    }

    override fun onDestroy() {
        db.close()
        super.onDestroy()
    }

    private fun buildShell() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(cream)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 17, 18, 14)
            setBackgroundColor(green)
        }
        header.addView(text("🐄  KandangKu", 24, Color.WHITE, true))
        header.addView(text("Manajemen Peternakan Sapi · Offline", 13, Color.rgb(225, 239, 226)))
        root.addView(header)

        val navScroll = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(Color.WHITE)
        }
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(7, 7, 7, 7)
        }
        listOf("Beranda", "Sapi", "Reproduksi", "Birahi", "IB", "Kebuntingan", "Kelahiran",
            "Pertumbuhan", "Kesehatan", "Pakan", "Keuangan", "Kalender").forEach { label ->
            nav.addView(button(label, small = true) { page = label; render() })
        }
        navScroll.addView(nav)
        root.addView(navScroll)

        val scroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 14, 14, 24)
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun render() {
        content.removeAllViews()
        if (page == "Beranda") {
            renderDashboard()
            return
        }
        if (page == "Kalender") {
            renderCalendar()
            return
        }
        if (page == "Sapi") {
            renderCattle()
            return
        }
        if (page == "Reproduksi") {
            renderReproduction()
            return
        }
        renderRecords(page)
    }

    private fun renderDashboard() {
        val cows = db.cows()
        val records = db.records()
        val pregnantCount = cows.count { cow -> isPregnant(cow.id) }
        val upcoming = upcomingEvents()
        val nearHeat = upcoming.count {
            it.second.startsWith("Birahi") &&
                runCatching { CattleMath.daysUntil(LocalDate.parse(it.first)) }.getOrNull()
                    ?.let { days -> days in 0L..7L } == true
        }
        val nearBirth = upcoming.count {
            it.second.startsWith("Kelahiran") &&
                runCatching { CattleMath.daysUntil(LocalDate.parse(it.first)) }.getOrNull()
                    ?.let { days -> days in 0L..30L } == true
        }
        val fattening = cows.count { it.program == "Fattening" }
        card {
            addView(text("Ringkasan kandang", 20, green, true))
            addView(text("Data disimpan di perangkat ini. Tidak perlu akun atau internet.", 14))
            val grid = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            val stats = listOf(
                "Total populasi" to cows.size,
                "Jantan" to cows.count { it.sex == "Jantan" },
                "Betina" to cows.count { it.sex == "Betina" },
                "Bunting" to pregnantCount,
                "Mendekati birahi" to nearHeat,
                "Mendekati kelahiran" to nearBirth,
                "Program penggemukan" to fattening,
                "Catatan kegiatan" to records.size
            )
            stats.chunked(2).forEach { row ->
                val line = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                row.forEach { (name, count) ->
                    val cell = TextView(this@MainActivity).apply {
                        text = "$count\n$name"
                        textSize = 15f
                        setTextColor(green)
                        setPadding(10, 14, 8, 14)
                        setBackgroundColor(Color.rgb(236, 248, 239))
                    }
                    line.addView(cell, LinearLayout.LayoutParams(0, -2, 1f).apply {
                        setMargins(3, 5, 3, 3)
                    })
                }
                grid.addView(line)
            }
            addView(grid)
        }
        card {
            addView(text("Pengingat terdekat", 18, green, true))
            val reminders = upcomingEvents().take(6)
            if (reminders.isEmpty()) addView(text("Belum ada jadwal. Tambahkan catatan birahi, IB, atau kegiatan kesehatan."))
            reminders.forEach { addView(text("${it.first}  ·  ${it.second}", 14)) }
            addView(button("Pantau birahi & kebuntingan") { page = "Reproduksi"; render() })
            addView(button("Buka kalender") { page = "Kalender"; render() })
        }
        card {
            addView(text("Mulai pencatatan", 18, green, true))
            addView(text("Tambahkan ternak terlebih dahulu, lalu catat reproduksi, kesehatan, pakan, pertumbuhan, dan keuangan."))
            addView(button("＋  Tambah sapi") { showCowForm(null) })
        }
        card {
            addView(text("Data & cadangan", 18, green, true))
            addView(text("Ekspor catatan ke CSV atau simpan cadangan lengkap untuk dipulihkan nanti."))
            val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(button("Ekspor CSV") { exportCsv() }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(button("Backup JSON") { backupJson() }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(row)
            addView(button("Pulihkan backup JSON") { restoreJson() })
        }
    }

    private fun renderCattle() {
        card {
            addView(text("Daftar sapi (${db.cows().size})", 20, green, true))
            addView(button("＋  Tambah sapi") { showCowForm(null) })
        }
        db.cows().forEach { cow ->
            card {
                addView(text("${cow.tag} · ${cow.name}", 18, green, true))
                addView(text("${cow.sex} · ${cow.breed.ifBlank { "Ras belum diisi" }} · ${cow.program}"))
                addView(text("Lahir ${cow.birthDate.ifBlank { "—" }} · ${formatWeight(cow.weight)} kg"))
                addView(text("Asal: ${cow.origin.ifBlank { "—" }} · Harga: ${money(cow.purchasePrice.toDouble())}"))
                if (cow.healthNotes.isNotBlank()) addView(text("Catatan kesehatan: ${cow.healthNotes}"))
                val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(button("Ubah") { showCowForm(cow) }, LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(button("Hapus") { confirmDeleteCow(cow) }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(row)
            }
        }
        if (db.cows().isEmpty()) emptyMessage("Belum ada data sapi.")
    }

    private fun renderReproduction() {
        card {
            addView(text("Pemantauan birahi & kebuntingan", 20, green, true))
            addView(text(
                "Perkiraan birahi memakai siklus rata-rata 21 hari dari tanggal birahi yang dicatat. " +
                    "Ini bukan deteksi tanda birahi secara fisik. Kebuntingan hanya ditandai setelah hasil " +
                    "pemeriksaan dimasukkan; aplikasi tidak dapat mendiagnosis kebuntingan secara fisik. " +
                    "Alur: catat birahi, catat IB bila dilakukan, lalu masukkan hasil pemeriksaan (perkiraan " +
                    "pemeriksaan awal 35 hari setelah IB; perkiraan lahir 283 hari setelah IB)."
            ))
        }
        val females = db.cows().filter { it.sex == "Betina" }
        if (females.isEmpty()) {
            emptyMessage("Belum ada sapi betina. Tambahkan sapi dengan jenis kelamin Betina untuk memulai.")
            return
        }
        females.forEach { cow ->
            val lastHeat = latestRecord(cow.id, "Birahi")
            val heatDate = lastHeat?.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val latestIb = latestRecord(cow.id, "IB")
            val latestCheck = latestRecord(cow.id, "Kebuntingan")
            val ibDate = latestIb?.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val checkIsCurrent = latestCheck != null &&
                (latestIb == null || latestCheck.date >= latestIb.date)
            val heatAfterPositiveCheck = latestCheck?.category == "Bunting" &&
                lastHeat != null && lastHeat.date > latestCheck.date
            val pregnant = checkIsCurrent && latestCheck?.category == "Bunting" && !heatAfterPositiveCheck
            val nextHeat = if (!pregnant) heatDate?.let { CattleMath.nextHeat(it) } else null
            val daysToHeat = nextHeat?.let { CattleMath.daysUntil(it) }
            val expectedDue = if (pregnant) {
                latestCheck?.let { customDate(it, "Tanggal perkiraan lahir") }
                    ?: ibDate?.let { CattleMath.dueDate(it) }
            } else {
                ibDate?.let { CattleMath.dueDate(it) }
            }
            val daysPregnant = ibDate?.let { CattleMath.gestationDays(it) }

            card {
                addView(text("${cow.tag} · ${cow.name}", 18, green, true))
                addView(text("Birahi terakhir: ${heatDate ?: "belum dicatat"}"))
                if (nextHeat != null && daysToHeat != null) {
                    val heatStatus = when {
                        daysToHeat == 0L -> "Perkiraan birahi hari ini"
                        daysToHeat <= 3L -> "Mendekati birahi · sekitar $daysToHeat hari lagi"
                        else -> "Perkiraan birahi $nextHeat · $daysToHeat hari lagi"
                    }
                    addView(text(heatStatus, 15, green, true))
                } else {
                    addView(text("Catat birahi terakhir untuk menghitung perkiraan siklus berikutnya."))
                }

                addView(text("Status kebuntingan", 15, Color.rgb(171, 130, 0), true))
                when {
                    pregnant -> {
                        addView(text("Bunting · berdasarkan pemeriksaan ${latestCheck?.date}"))
                        if (daysPregnant != null) {
                            val gestationMonths = daysPregnant / 30
                            addView(text("Usia dari tanggal IB: $daysPregnant hari (sekitar $gestationMonths bulan)"))
                        } else {
                            addView(text("Tanggal IB belum dicatat; usia kebuntingan belum dapat dihitung."))
                        }
                        if (expectedDue != null) {
                            val daysToDue = CattleMath.daysUntil(expectedDue)
                            val dueStatus = if (daysToDue >= 0) "$daysToDue hari lagi"
                            else "terlewat ${-daysToDue} hari; perbarui perkiraan setelah pemeriksaan"
                            addView(text("Perkiraan melahirkan: $expectedDue ($dueStatus)"))
                        } else {
                            addView(text("Catat tanggal IB atau isi perkiraan lahir pada pemeriksaan."))
                        }
                    }
                    heatAfterPositiveCheck -> {
                        addView(text("Perlu pemeriksaan ulang: birahi tercatat setelah hasil bunting ${latestCheck?.date}."))
                        if (expectedDue != null) addView(text("Perkiraan lahir sementara: $expectedDue"))
                    }
                    checkIsCurrent && latestCheck?.category == "Tidak bunting" ->
                        addView(text("Tidak bunting · pemeriksaan terakhir ${latestCheck?.date}"))
                    latestIb != null -> {
                        val checkDate = ibDate?.plusDays(35)
                        addView(text("Menunggu pemeriksaan kebuntingan setelah IB ${latestIb.date}"))
                        if (daysPregnant != null) addView(text("Hari ke-$daysPregnant sejak IB"))
                        if (checkDate != null) {
                            val daysToCheck = CattleMath.daysUntil(checkDate)
                            val checkStatus = if (daysToCheck >= 0) {
                                "Jadwalkan pemeriksaan sekitar $checkDate (dalam $daysToCheck hari)"
                            } else {
                                "Pemeriksaan sebaiknya dilakukan; jadwal $checkDate terlewat ${-daysToCheck} hari"
                            }
                            addView(text(checkStatus))
                        }
                        if (expectedDue != null) addView(text("Perkiraan lahir jika bunting: $expectedDue"))
                    }
                    else -> addView(text("Belum ada hasil pemeriksaan kebuntingan yang dicatat."))
                }

                val actions = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                actions.addView(button("Catat birahi") {
                    showRecordForm("Birahi", null, cow.id)
                }, LinearLayout.LayoutParams(0, -2, 1f))
                actions.addView(button("Catat IB") {
                    showRecordForm("IB", null, cow.id)
                }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(actions)
                addView(button("Catat pemeriksaan kebuntingan") {
                    showRecordForm("Kebuntingan", null, cow.id)
                })
            }
        }
    }

    private fun latestRecord(cowId: Long, module: String): FarmRecord? =
        db.recordsForCow(cowId, module).maxByOrNull { it.date }

    private fun isPregnant(cowId: Long): Boolean {
        val check = latestRecord(cowId, "Kebuntingan") ?: return false
        val insemination = latestRecord(cowId, "IB")
        val laterHeat = latestRecord(cowId, "Birahi")?.date?.let { it > check.date } == true
        return check.category == "Bunting" &&
            (insemination == null || check.date >= insemination.date) && !laterHeat
    }

    private fun renderRecords(module: String) {
        card {
            addView(text(labels[module] ?: module, 20, green, true))
            addView(button("＋  Tambah catatan") { showRecordForm(module, null) })
        }
        val records = db.records(module)
        records.forEach { record ->
            val cowName = record.cowId?.let { db.cow(it)?.let { cow -> "${cow.tag} · ${cow.name}" } }
                ?: "Kandang"
            card {
                addView(text("${record.date} · ${record.category}", 17, green, true))
                addView(text(cowName))
                if (module == "IB" || module == "Kebuntingan") {
                    val ibDate = if (module == "IB") record.date else {
                        record.cowId?.let { db.recordsForCow(it, "IB").maxByOrNull { entry -> entry.date }?.date }
                    }
                    val parsedIb = ibDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    if (parsedIb != null) {
                        val days = CattleMath.gestationDays(parsedIb)
                        val due = if (module == "Kebuntingan") {
                            record.details.split(" · ").firstOrNull { it.startsWith("Tanggal perkiraan lahir: ") }
                                ?.substringAfter(": ")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                                ?: CattleMath.dueDate(parsedIb)
                        } else CattleMath.dueDate(parsedIb)
                        addView(text("Usia kebuntingan: $days hari · Perkiraan lahir: $due", 13))
                    }
                }
                if (record.details.isNotBlank()) addView(text(record.details))
                if (record.amount > 0) addView(text(money(record.amount)))
                val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(button("Ubah") { showRecordForm(module, record) }, LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(button("Hapus") { confirmDeleteRecord(record) }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(row)
            }
        }
        if (records.isEmpty()) emptyMessage("Belum ada catatan ${labels[module]?.lowercase(Locale.ROOT) ?: module.lowercase(Locale.ROOT)}.")
    }

    private fun renderCalendar() {
        card {
            addView(text("Kalender kegiatan", 20, green, true))
            addView(text("Jadwal dihitung dari tanggal yang dicatat. Pengingat lokal dijadwalkan pukul 09.00."))
            addView(text("Birahi hijau · IB biru · Kebuntingan kuning · Kelahiran merah · Kesehatan ungu", 13))
        }
        val events = upcomingEvents()
        events.forEach { (date, label) ->
            val module = label.substringBefore(" · ")
            val color = when (module) {
                "Birahi" -> Color.rgb(31, 120, 63)
                "IB" -> Color.rgb(34, 111, 190)
                "Kebuntingan" -> Color.rgb(171, 130, 0)
                "Kelahiran" -> Color.rgb(190, 48, 48)
                else -> Color.rgb(121, 77, 160)
            }
            card {
                addView(text(date, 15, color, true))
                addView(text(label.substringAfter(" · "), 14))
            }
        }
        if (events.isEmpty()) emptyMessage("Belum ada jadwal yang dapat ditampilkan.")
    }

    private fun upcomingEvents(): List<Pair<String, String>> {
        val today = LocalDate.now()
        val result = mutableListOf<Pair<LocalDate, String>>()
        db.records().forEach { record ->
            val date = runCatching { LocalDate.parse(record.date) }.getOrNull() ?: return@forEach
            val cow = record.cowId?.let { db.cow(it)?.name } ?: "Kandang"
            when (record.module) {
                "Birahi" -> {
                    if (record.cowId?.let { isPregnant(it) } != true) {
                        if (date >= today && date <= today.plusDays(60)) result += date to "Birahi · $cow"
                        val next = CattleMath.nextHeat(date, today)
                        if (next <= today.plusDays(60)) result += next to "Birahi · $cow (perkiraan)"
                    }
                }
                "IB" -> {
                    val cowId = record.cowId
                    val isLatestIb = cowId == null || latestRecord(cowId, "IB")?.id == record.id
                    if (isLatestIb) {
                        if (date >= today && date <= today.plusDays(60)) result += date to "IB · $cow"
                        val check = cowId?.let { latestRecord(it, "Kebuntingan") }
                        val hasCurrentCheck = check != null && check.date >= record.date
                        if (!hasCurrentCheck) {
                            val checkDate = date.plusDays(35)
                            if (checkDate >= today && checkDate <= today.plusDays(60))
                                result += checkDate to "Kebuntingan · Periksa $cow"
                        }
                        val confirmedCheck = check?.takeIf { it.category == "Bunting" }
                        if (!hasCurrentCheck || confirmedCheck != null) {
                            val due = confirmedCheck?.let {
                                customDate(it, "Tanggal perkiraan lahir")
                            } ?: CattleMath.dueDate(date)
                            if (due >= today && due <= today.plusDays(60)) {
                                val needsReview = cowId != null && confirmedCheck != null &&
                                    latestRecord(cowId, "Birahi")?.date?.let { it > confirmedCheck.date } == true
                                val label = if (needsReview) "Kelahiran · Perlu pemeriksaan ulang $cow"
                                else "Kelahiran · Perkiraan $cow"
                                result += due to label
                            }
                        }
                    }
                }
                "Kebuntingan" -> if (record.category == "Bunting") {
                    val ib = db.recordsForCow(record.cowId ?: -1, "IB").maxByOrNull { it.date }
                    val due = customDate(record, "Tanggal perkiraan lahir") ?: ib?.let {
                        runCatching { CattleMath.dueDate(LocalDate.parse(it.date)) }.getOrNull()
                    }
                    if (due != null && due >= today && due <= today.plusDays(60))
                        result += due to "Kelahiran · Perkiraan $cow"
                }
                "Kesehatan" -> {
                    val next = customDate(record, "Pengingat berikutnya (YYYY-MM-DD)")
                    if (next != null && next >= today && next <= today.plusDays(60))
                        result += next to "Kesehatan · $cow"
                }
                "Pertumbuhan" ->
                    if (date >= today && date <= today.plusDays(60)) result += date to "${record.module} · $cow"
            }
        }
        return result.distinctBy { (date, label) -> date to label.removeSuffix(" (perkiraan)") }
            .sortedBy { it.first }.map { it.first.toString() to it.second }
    }

    private fun showCowForm(cow: Cow?) {
        val fields = linkedMapOf(
            "Nomor identitas *" to (cow?.tag ?: ""),
            "Nama sapi *" to (cow?.name ?: ""),
            "Ras" to (cow?.breed ?: ""),
            "Tanggal lahir (YYYY-MM-DD)" to (cow?.birthDate ?: ""),
            "Berat badan (kg)" to (cow?.weight?.takeIf { it > 0 }?.toString() ?: ""),
            "Asal pembelian" to (cow?.origin ?: ""),
            "Harga pembelian (Rp)" to (cow?.purchasePrice?.takeIf { it > 0 }?.toString() ?: ""),
            "Catatan kesehatan" to (cow?.healthNotes ?: "")
        )
        val form = formDialog(
            if (cow == null) "Tambah sapi" else "Ubah sapi",
            fields,
            listOf(
                "Jenis kelamin" to listOf("Betina", "Jantan"),
                "Program" to listOf("Breeding", "Fattening")
            ),
            initialFirstChoice = if (cow?.sex == "Jantan") 1 else 0,
            initialOtherChoices = listOf(if (cow?.program == "Fattening") 1 else 0)
        ) { values, choices ->
            val tag = values[0].trim()
            val name = values[1].trim()
            require(tag.isNotEmpty() && name.isNotEmpty()) { "Nomor identitas dan nama wajib diisi." }
            val birth = values[3].trim()
            if (birth.isNotEmpty()) LocalDate.parse(birth)
            val weight = parseAmount(values[4], "Berat badan")
            val price = parseAmount(values[6], "Harga")
            val content = ContentValues().apply {
                put("tag", tag); put("name", name); put("breed", values[2].trim())
                put("birth_date", birth); put("weight", weight)
                put("origin", values[5].trim()); put("purchase_price", price.toLong())
                put("health_notes", values[7].trim())
                put("sex", choices[0]); put("program", choices[1])
            }
            if (cow == null) db.addCow(content) else db.updateCow(cow.id, content)
            page = "Sapi"
            render()
        }
        form.show()
    }

    private fun showRecordForm(module: String, record: FarmRecord?, selectedCowId: Long? = null) {
        val cowOptions = listOf("Kandang") + db.cows().map { "${it.tag} · ${it.name}" }
        val initialCow = (record?.cowId ?: selectedCowId)?.let { id ->
            db.cows().indexOfFirst { it.id == id }.let { index -> if (index >= 0) index + 1 else 0 }
        } ?: 0
        val config = when (module) {
            "Birahi" -> listOf("Catatan birahi" to "Tanda birahi/catatan")
            "IB" -> listOf("Pejantan/semen" to "Kode pejantan/semen", "Inseminator" to "Nomor inseminator", "Catatan" to "Pelaksanaan IB")
            "Kebuntingan" -> listOf("Tanggal perkiraan lahir" to "YYYY-MM-DD (opsional)", "Catatan pemeriksaan" to "Hasil pemeriksaan")
            "Kelahiran" -> listOf("Jenis kelamin pedet" to "Jantan / Betina", "Berat lahir (kg)" to "Berat lahir", "Kondisi induk" to "Catatan", "Kondisi pedet" to "Catatan")
            "Pertumbuhan" -> listOf("Berat badan (kg)" to "Berat", "Tinggi badan (cm)" to "Tinggi")
            "Kesehatan" -> listOf("Penyakit/tindakan" to "Penyakit, obat, vitamin, vaksin atau cacing", "Pengingat berikutnya (YYYY-MM-DD)" to "Tanggal pengobatan berikutnya")
            "Pakan" -> listOf("Jenis pakan" to "Hijauan, konsentrat, mineral", "Jumlah harian (kg)" to "Jumlah", "Biaya (Rp)" to "Biaya pakan", "Catatan" to "Keterangan")
            else -> listOf("Keterangan" to "Keterangan transaksi", "Jumlah (Rp)" to "Nilai")
        }
        val values = linkedMapOf(
            "Tanggal (YYYY-MM-DD) *" to (record?.date ?: LocalDate.now().toString())
        )
        config.forEach { (name, _) ->
            values[name] = if (record == null) "" else valueFor(module, record, name)
        }
        val choices = mutableListOf<Pair<String, List<String>>>()
        choices += "Sapi" to cowOptions
        if (module == "Keuangan") choices += "Jenis transaksi" to listOf("Pengeluaran", "Pemasukan")
        if (module == "Kebuntingan") choices += "Status" to listOf("Bunting", "Tidak bunting")
        val dialog = formDialog(
            if (record == null) "Tambah ${labels[module]?.lowercase(Locale.ROOT)}" else "Ubah catatan",
            values, choices, initialCow,
            choices.drop(1).map { (_, options) ->
                record?.category?.let { options.indexOf(it) }?.coerceAtLeast(0) ?: 0
            }
        ) { entered, selected ->
            val date = entered[0].trim()
            LocalDate.parse(date)
            if (module in setOf("Birahi", "IB", "Kebuntingan") && LocalDate.parse(date).isAfter(LocalDate.now())) {
                error("Tanggal catatan reproduksi tidak boleh di masa depan.")
            }
            if (module == "Kebuntingan" && entered.getOrNull(1)?.isNotBlank() == true) {
                LocalDate.parse(entered[1].trim())
            }
            if (module == "Kesehatan" && entered.getOrNull(2)?.isNotBlank() == true) {
                LocalDate.parse(entered[2].trim())
            }
            val cow = if (selected[0] == "Kandang") null else db.cows().getOrNull(cowOptions.indexOf(selected[0]) - 1)?.id
            if (module in setOf("Birahi", "IB", "Kebuntingan", "Kelahiran") && cow == null) {
                error("Pilih sapi untuk catatan reproduksi.")
            }
            val category = when (module) {
                "Birahi" -> "Birahi"
                "IB" -> "IB"
                "Kebuntingan" -> selected.getOrElse(1) { "Bunting" }
                "Kelahiran" -> "Kelahiran"
                "Pertumbuhan" -> "Penimbangan"
                "Kesehatan" -> "Pengobatan"
                "Pakan" -> "Pemberian pakan"
                else -> selected.getOrElse(1) { "Pengeluaran" }
            }
            val details = config.mapIndexed { index, (name, _) ->
                val value = entered[index + 1].trim()
                if (value.isBlank()) null else "$name: $value"
            }.filterNotNull().joinToString(" · ")
            val amountIndex = when (module) {
                "Pakan" -> 3
                "Keuangan" -> 2
                else -> -1
            }
            val amount = if (amountIndex >= 0) parseAmount(entered[amountIndex], "Jumlah") else 0.0
            val newRecord = FarmRecord(record?.id ?: 0, module, cow, date, category, details, amount)
            val id = if (record == null) db.addRecord(newRecord) else {
                db.updateRecord(record.id, newRecord)
                record.id
            }
            val saved = newRecord.copy(id = id)
            if (module == "IB" && cow != null) {
                db.recordsForCow(cow, "IB").filter { it.id != id }
                    .forEach { ReminderScheduler.cancelRecord(this, it.id) }
            }
            ReminderScheduler.scheduleRecord(this, saved)
            if (module == "Kebuntingan" && cow != null) {
                latestRecord(cow, "IB")?.let { ReminderScheduler.scheduleRecord(this, it) }
            }
            if (module == "Pertumbuhan" && cow != null) {
                val latest = db.recordsForCow(cow, "Pertumbuhan").maxByOrNull { it.date }
                if (latest?.id == id) {
                    val latestWeight = Regex("Berat badan \\(kg\\): ([\\d.,]+)")
                        .find(details)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()
                    if (latestWeight != null) {
                        db.updateCow(cow, ContentValues().apply { put("weight", latestWeight) })
                    }
                }
            }
            if (module == "Kelahiran" && cow != null) {
                maybeAddCalf(entered[1], entered[2], date, cow)
            }
            page = if (page == "Reproduksi") "Reproduksi" else module
            render()
        }
        dialog.show()
    }

    private fun valueFor(module: String, record: FarmRecord, field: String): String {
        val prefix = "$field: "
        val part = record.details.split(" · ").firstOrNull { it.startsWith(prefix) }
        return when {
            part != null -> part.removePrefix(prefix)
            module == "Keuangan" && field.startsWith("Keterangan") -> record.details
            module == "Keuangan" && field.startsWith("Jumlah") -> record.amount.toString()
            module == "Pakan" && field.startsWith("Biaya") -> record.amount.toString()
            module == "Kebuntingan" && field == "Hasil" -> record.category
            else -> ""
        }
    }

    private fun customDate(record: FarmRecord, field: String): LocalDate? {
        val value = record.details.split(" · ").firstOrNull { it.startsWith("$field: ") }
            ?.substringAfter(": ") ?: return null
        return runCatching { LocalDate.parse(value) }.getOrNull()
    }

    private fun maybeAddCalf(sexEntry: String, weightEntry: String, birth: String, motherId: Long) {
        val sex = Regex("(?i)\\b(jantan|betina)\\b").find(sexEntry)?.value
            ?.replaceFirstChar { it.uppercase() } ?: return
        val weight = Regex("\\d+(?:[.,]\\d+)?").find(weightEntry)?.value
            ?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
        val mother = db.cow(motherId) ?: return
        val calfTag = "${mother.tag}-PED-${birth.replace("-", "")}"
        if (db.cows().any { it.tag == calfTag }) return
        db.addCow(ContentValues().apply {
            put("tag", calfTag); put("name", "Pedet $calfTag"); put("sex", sex)
            put("birth_date", birth); put("weight", weight); put("program", "Breeding")
            put("origin", "Lahir dari ${mother.tag}")
        })
    }

    private fun formDialog(
        title: String,
        fields: LinkedHashMap<String, String>,
        choices: List<Pair<String, List<String>>>,
        initialFirstChoice: Int = 0,
        initialOtherChoices: List<Int> = emptyList(),
        onSave: (List<String>, List<String>) -> Unit
    ): AlertDialog {
        val scroll = ScrollView(this)
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 10, 22, 8)
        }
        val inputs = fields.map { (label, initial) ->
            form.addView(text(label, 13, Color.DKGRAY, true))
            EditText(this).apply {
                setText(initial)
                textSize = 16f
                hint = label
                setSingleLine(true)
                setPadding(12, 8, 12, 8)
                form.addView(this, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 2, 0, 10) })
            }
        }
        val spinners = choices.mapIndexed { index, (label, values) ->
            form.addView(text(label, 13, Color.DKGRAY, true))
            Spinner(this).apply {
                adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, values)
                val selection = if (index == 0) initialFirstChoice else initialOtherChoices.getOrNull(index - 1) ?: 0
                setSelection(selection.coerceIn(values.indices))
                form.addView(this, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 2, 0, 10) })
            }
        }
        scroll.addView(form)
        val dialog = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(scroll)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                try {
                    onSave(inputs.map { it.text.toString() }, spinners.map { it.selectedItem.toString() })
                    dialog.dismiss()
                    toast("Data tersimpan di perangkat.")
                } catch (error: Exception) {
                    toast(error.message ?: "Data tidak dapat disimpan.")
                }
            }
        }
        return dialog
    }

    private fun confirmDeleteCow(cow: Cow) {
        AlertDialog.Builder(this)
            .setTitle("Hapus ${cow.tag}?")
            .setMessage("Riwayat kegiatan yang terhubung dengan sapi ini juga akan dihapus.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                db.records().filter { it.cowId == cow.id }
                    .forEach { ReminderScheduler.cancelRecord(this, it.id) }
                db.deleteCow(cow.id)
                render()
            }
            .show()
    }

    private fun confirmDeleteRecord(record: FarmRecord) {
        AlertDialog.Builder(this)
            .setTitle("Hapus catatan?")
            .setMessage("Catatan ${record.category} tanggal ${record.date} akan dihapus.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                ReminderScheduler.cancelRecord(this, record.id)
                db.deleteRecord(record.id)
                if (record.module == "Kebuntingan" && record.cowId != null) {
                    latestRecord(record.cowId, "IB")?.let { ReminderScheduler.scheduleRecord(this, it) }
                }
                if (record.module == "IB" && record.cowId != null) {
                    latestRecord(record.cowId, "IB")?.let { ReminderScheduler.scheduleRecord(this, it) }
                }
                render()
            }
            .show()
    }

    private fun exportCsv() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/csv"
            putExtra(Intent.EXTRA_TITLE, "kandangku-${LocalDate.now()}.csv")
        }
        startActivityForResult(intent, REQUEST_CSV)
    }

    private fun backupJson() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "kandangku-backup-${LocalDate.now()}.json")
        }
        startActivityForResult(intent, REQUEST_BACKUP)
    }

    private fun restoreJson() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }
        startActivityForResult(intent, REQUEST_RESTORE)
    }

    @Deprecated("Handled for Android document picker compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        try {
            when (requestCode) {
                REQUEST_CSV -> contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(csv()) }
                    ?: error("File tidak dapat dibuat.")
                REQUEST_BACKUP -> contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(db.databaseBackup()) }
                    ?: error("File tidak dapat dibuat.")
                REQUEST_RESTORE -> {
                    val json = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("File tidak dapat dibaca.")
                    AlertDialog.Builder(this)
                        .setTitle("Pulihkan cadangan?")
                        .setMessage("Data saat ini akan diganti dengan isi file backup.")
                        .setNegativeButton("Batal", null)
                        .setPositiveButton("Pulihkan") { _, _ ->
                            try {
                                db.records().forEach { ReminderScheduler.cancelRecord(this, it.id) }
                                db.restoreBackup(json)
                                db.records().forEach { ReminderScheduler.scheduleRecord(this, it) }
                                render()
                                toast("Cadangan berhasil dipulihkan.")
                            } catch (error: Exception) {
                                toast(error.message ?: "Cadangan tidak dapat dipulihkan.")
                            }
                        }.show()
                }
            }
            if (requestCode == REQUEST_CSV || requestCode == REQUEST_BACKUP) toast("File berhasil disimpan.")
        } catch (error: Exception) {
            toast(error.message ?: "Gagal mengakses file.")
        }
    }

    private fun csv(): String {
        val rows = mutableListOf("tipe,nomor_sapi,nama_sapi,tanggal,kategori,detail,jumlah")
        db.cows().forEach { cow ->
            rows += listOf("sapi", cow.tag, cow.name, cow.birthDate, cow.sex, cow.program, cow.weight.toString())
                .joinToString(",") { csvField(it) }
        }
        db.records().forEach { record ->
            val cow = record.cowId?.let { db.cow(it) }
            rows += listOf(record.module, cow?.tag.orEmpty(), cow?.name.orEmpty(), record.date,
                record.category, record.details, record.amount.toString())
                .joinToString(",") { csvField(it) }
        }
        return rows.joinToString("\r\n")
    }

    private fun csvField(value: String): String = "\"${value.replace("\"", "\"\"")}\""

    private fun emptyMessage(message: String) {
        card { addView(text(message, 15, Color.GRAY)) }
    }

    private fun card(block: LinearLayout.() -> Unit) {
        val view = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(15, 14, 15, 13)
            setBackgroundColor(Color.WHITE)
            elevation = 2f
            block()
        }
        content.addView(view, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, 12) })
    }

    private fun text(value: String, size: Int = 14, color: Int = Color.rgb(40, 50, 42), bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 3, 0, 5)
        }

    private fun button(label: String, small: Boolean = false, action: () -> Unit) =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = if (small) 13f else 14f
            setTextColor(Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(green))
            setPadding(if (small) 10 else 14, 0, if (small) 10 else 14, 0)
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(
                if (small) ViewGroup.LayoutParams.WRAP_CONTENT else -1, -2
            ).apply { setMargins(3, 5, 3, 3) }
        }

    private fun parseAmount(raw: String, label: String): Double {
        if (raw.isBlank()) return 0.0
        val value = raw.replace(",", ".").toDoubleOrNull()
            ?: throw IllegalArgumentException("$label harus berupa angka.")
        require(value >= 0) { "$label tidak boleh negatif." }
        return value
    }

    private fun money(value: Double): String =
        "Rp " + String.format(Locale("id", "ID"), "%,.0f", value)

    private fun formatWeight(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    companion object {
        private const val REQUEST_CSV = 10
        private const val REQUEST_BACKUP = 11
        private const val REQUEST_RESTORE = 12
    }
}
