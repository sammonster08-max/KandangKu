package id.kandangku.pro.ui

import id.kandangku.pro.data.*
import id.kandangku.pro.domain.Rules
import java.time.Instant
import java.time.LocalDate

enum class Kind { TEXT, MULTI, DATE, DECIMAL, INTEGER, MONEY, CHOICE, CATTLE, FEED, PHOTO }

data class Field(
    val key: String, val label: String, val kind: Kind = Kind.TEXT, val required: Boolean = false,
    val options: List<String> = emptyList(), val default: String = "",
)

data class Row(val id: Long, val title: String, val subtitle: String, val cattleId: Long? = null, val date: String = "")

/** Deskripsi satu jenis catatan: daftar, formulir, simpan, dan hapus. */
class Module(
    val key: String,
    val title: String,
    val fields: (AppSettings) -> List<Field>,
    val rows: (Snapshot, AppSettings) -> List<Row>,
    val values: (Snapshot, Long) -> Map<String, String>,
    val save: (Repository, Long, Map<String, String>, AppSettings) -> Unit,
    val delete: ((Repository, Long) -> Unit)?,
    val note: String = "",
)

private fun Map<String, String>.s(k: String) = this[k]?.trim().orEmpty()
private fun Map<String, String>.d(k: String) = Rules.parseDecimal(s(k))
private fun Map<String, String>.id(k: String) = s(k).toLongOrNull()
private fun num(v: Double?) = v?.let { Rules.number(it) }.orEmpty()
private fun today() = LocalDate.now().toString()
private fun join(vararg parts: String) = parts.filter { it.isNotBlank() }.joinToString(" | ")

private val cattleField = Field("cattleId", "Sapi", Kind.CATTLE, true)
private val optionalCattle = Field("cattleId", "Sapi (kosongkan bila umum)", Kind.CATTLE)
private fun dateField(label: String = "Tanggal") = Field("date", label, Kind.DATE, true, default = today())
private val notesField = Field("notes", "Catatan", Kind.MULTI)
private val payments = listOf("Tunai", "Transfer", "QRIS", "Lainnya")
private val sexes = listOf("Betina", "Jantan")

/** Membuat modul CRUD biasa untuk satu entitas. */
private fun <T> crud(
    key: String, title: String, fields: (AppSettings) -> List<Field>,
    list: (Snapshot) -> List<T>, idOf: (T) -> Long, dao: (AppDatabase) -> BaseDao<T>,
    row: (T, Snapshot, AppSettings) -> Row,
    toForm: (T) -> Map<String, String>,
    build: (Long, Map<String, String>, AppSettings) -> T,
    note: String = "",
) = Module(
    key, title, fields,
    rows = { s, p -> list(s).map { row(it, s, p) } },
    values = { s, id -> list(s).firstOrNull { idOf(it) == id }?.let(toForm) ?: emptyMap() },
    save = { repo, id, v, p -> val item = build(id, v, p); if (id == 0L) dao(repo.db).insert(item) else dao(repo.db).update(item) },
    delete = { repo, id -> list(repo.load()).firstOrNull { idOf(it) == id }?.let { dao(repo.db).delete(it) } },
    note = note,
)

private val cattleModule = Module(
    "cattle", "Data Sapi",
    fields = {
        listOf(
            Field("photoUri", "Foto", Kind.PHOTO),
            Field("code", "Kode sapi (unik)", required = true),
            Field("name", "Nama/panggilan"),
            Field("breed", "Jenis/ras"),
            Field("sex", "Jenis kelamin", Kind.CHOICE, true, sexes, "Betina"),
            Field("birthDate", "Tanggal lahir", Kind.DATE),
            Field("birthDateEstimated", "Tanggal lahir hanya perkiraan?", Kind.CHOICE, true, listOf("Tidak", "Ya"), "Tidak"),
            Field("ageMonths", "Atau perkiraan umur (bulan), bila tanggal lahir kosong", Kind.INTEGER),
            Field("colorMarks", "Warna/ciri"),
            Field("origin", "Asal"),
            Field("purchaseDate", "Tanggal pembelian", Kind.DATE),
            Field("purchasePrice", "Harga beli (Rp)", Kind.MONEY),
            Field("status", "Status", Kind.CHOICE, true, listOf("Aktif", "Dijual", "Mati"), "Aktif"),
            Field("archived", "Diarsipkan?", Kind.CHOICE, true, listOf("Tidak", "Ya"), "Tidak"),
            notesField,
        )
    },
    rows = { s, _ -> s.cattle.map { Row(it.id, s.cattleName(it.id), join(it.breed, it.sex, it.status, if (it.archived) "Arsip" else ""), it.id) } },
    values = { s, id ->
        s.cattle.firstOrNull { it.id == id }?.let {
            mapOf("photoUri" to it.photoUri, "code" to it.code, "name" to it.name, "breed" to it.breed, "sex" to it.sex,
                "birthDate" to it.birthDate, "birthDateEstimated" to if (it.birthDateEstimated) "Ya" else "Tidak",
                "colorMarks" to it.colorMarks, "origin" to it.origin, "purchaseDate" to it.purchaseDate,
                "purchasePrice" to it.purchasePrice?.toString().orEmpty(), "status" to it.status,
                "archived" to if (it.archived) "Ya" else "Tidak", "notes" to it.notes)
        } ?: emptyMap()
    },
    save = { repo, id, v, _ ->
        val code = v.s("code")
        require(repo.db.cattle().all().none { it.id != id && it.code.equals(code, true) }) { "Kode sapi $code sudah dipakai." }
        val age = v.s("ageMonths").toLongOrNull()
        val estimatedFromAge = v.s("birthDate").isBlank() && age != null
        val item = Cattle(id, code, v.s("name"), v.s("photoUri"), v.s("breed"), v.s("sex"),
            if (estimatedFromAge) LocalDate.now().minusMonths(age!!).toString() else v.s("birthDate"),
            estimatedFromAge || v.s("birthDateEstimated") == "Ya",
            v.s("colorMarks"), v.s("origin"), v.s("purchaseDate"), Rules.parseMoney(v.s("purchasePrice")),
            v.s("status"), v.s("archived") == "Ya", v.s("notes"))
        if (id == 0L) repo.db.cattle().insert(item) else repo.db.cattle().update(item)
    },
    delete = { repo, id ->
        require(!repo.hasHistory(id)) { "Sapi ini memiliki riwayat. Gunakan Arsipkan (ubah 'Diarsipkan?' menjadi Ya)." }
        repo.db.cattle().all().firstOrNull { it.id == id }?.let { repo.db.cattle().delete(it) }
    },
)

private val weightModule = crud(
    "weight", "Timbang & Pertumbuhan",
    { listOf(cattleField, dateField("Tanggal timbang"), Field("weightKg", "Bobot (kg)", Kind.DECIMAL, true),
        Field("heightCm", "Tinggi (cm)", Kind.DECIMAL), Field("lengthCm", "Panjang badan (cm)", Kind.DECIMAL),
        Field("bodyCondition", "Kondisi tubuh", Kind.CHOICE, options = listOf("Sangat kurus", "Kurus", "Sedang", "Gemuk", "Sangat gemuk")), notesField) },
    { it.weights }, { it.id }, { it.weights() },
    { r, s, p -> Row(r.id, "${Rules.number(r.weightKg)} kg - ${s.cattleName(r.cattleId)}", join(Rules.formatDate(r.date, p.dateFormat), r.bodyCondition), r.cattleId, r.date) },
    { mapOf("cattleId" to "${it.cattleId}", "date" to it.date, "weightKg" to num(it.weightKg), "heightCm" to num(it.heightCm),
        "lengthCm" to num(it.lengthCm), "bodyCondition" to it.bodyCondition, "notes" to it.notes) },
    { id, v, _ ->
        val kg = v.d("weightKg")!!
        require(kg > 0 && kg < 2500) { "Bobot harus antara 0 dan 2500 kg." }
        WeightRecord(id, v.id("cattleId")!!, v.s("date"), kg, v.d("heightCm"), v.d("lengthCm"), v.s("bodyCondition"), v.s("notes"))
    },
)

private val heatModule = crud(
    "heat", "Birahi",
    { listOf(cattleField, dateField("Tanggal birahi"), Field("signs", "Tanda birahi", Kind.MULTI, true),
        Field("observation", "Pengamatan", Kind.MULTI),
        Field("nextEstimate", "Perkiraan birahi berikutnya (kosong = otomatis +${it.cycleDays} hari)", Kind.DATE)) },
    { it.heats }, { it.id }, { it.heats() },
    { r, s, p -> Row(r.id, s.cattleName(r.cattleId), join(Rules.formatDate(r.date, p.dateFormat), r.signs, "Berikutnya (perkiraan): ${Rules.formatDate(r.nextEstimate, p.dateFormat)}"), r.cattleId, r.date) },
    { mapOf("cattleId" to "${it.cattleId}", "date" to it.date, "signs" to it.signs, "observation" to it.observation, "nextEstimate" to it.nextEstimate) },
    { id, v, p -> HeatRecord(id, v.id("cattleId")!!, v.s("date"), v.s("signs"), v.s("observation"),
        v.s("nextEstimate").ifBlank { Rules.addDays(v.s("date"), p.cycleDays) }) },
)

private val breedingModule = crud(
    "breeding", "IB / Perkawinan",
    { listOf(cattleField, dateField("Tanggal IB/kawin"), Field("method", "Metode", Kind.CHOICE, true, listOf("IB", "Kawin alam"), "IB"),
        Field("bullOrSemen", "Pejantan/semen"), Field("officer", "Petugas"), Field("result", "Hasil pemeriksaan"), notesField) },
    { it.breedings }, { it.id }, { it.breedings() },
    { r, s, p -> Row(r.id, "${r.method} - ${s.cattleName(r.cattleId)}", join(Rules.formatDate(r.date, p.dateFormat), r.bullOrSemen, r.result), r.cattleId, r.date) },
    { mapOf("cattleId" to "${it.cattleId}", "date" to it.date, "method" to it.method, "bullOrSemen" to it.bullOrSemen,
        "officer" to it.officer, "result" to it.result, "notes" to it.notes) },
    { id, v, _ -> BreedingRecord(id, v.id("cattleId")!!, v.s("date"), v.s("method"), v.s("bullOrSemen"), v.s("officer"), v.s("result"), v.s("notes")) },
)

private val pregnancyModule = crud(
    "pregnancy", "Kebuntingan",
    { listOf(cattleField, Field("referenceDate", "Tanggal IB/kawin acuan", Kind.DATE, true), Field("examDate", "Tanggal pemeriksaan", Kind.DATE),
        Field("result", "Status", Kind.CHOICE, true, listOf("Belum dipastikan", "Bunting", "Tidak bunting", "Keguguran"), "Belum dipastikan"),
        Field("estimatedDueDate", "Perkiraan lahir (kosong = acuan +${it.gestationDays} hari)", Kind.DATE), notesField) },
    { it.pregnancies }, { it.id }, { it.pregnancies() },
    { r, s, p -> Row(r.id, "${r.result} - ${s.cattleName(r.cattleId)}", join("Acuan ${Rules.formatDate(r.referenceDate, p.dateFormat)}",
        if (r.result == "Bunting") "Perkiraan lahir ${Rules.formatDate(r.estimatedDueDate, p.dateFormat)}" else ""), r.cattleId, r.referenceDate) },
    { mapOf("cattleId" to "${it.cattleId}", "referenceDate" to it.referenceDate, "examDate" to it.examDate, "result" to it.result,
        "estimatedDueDate" to it.estimatedDueDate, "notes" to it.notes) },
    { id, v, p -> PregnancyRecord(id, v.id("cattleId")!!, v.s("referenceDate"), v.s("examDate"), v.s("result"),
        v.s("estimatedDueDate").ifBlank { Rules.addDays(v.s("referenceDate"), p.gestationDays) }, v.s("notes")) },
    note = "Tanggal kelahiran hanya perkiraan, bukan kepastian medis.",
)

private val birthModule = Module(
    "birth", "Kelahiran",
    fields = {
        listOf(Field("cattleId", "Induk", Kind.CATTLE, true), dateField("Tanggal lahir"), Field("calfCode", "Kode anak"),
            Field("calfSex", "Jenis kelamin anak", Kind.CHOICE, options = sexes), Field("birthWeightKg", "Bobot lahir (kg)", Kind.DECIMAL),
            Field("motherCondition", "Kondisi induk"), Field("calfCondition", "Kondisi anak"), Field("assistance", "Bantuan kelahiran"), notesField,
            Field("addCalf", "Tambahkan anak ke Data Sapi?", Kind.CHOICE, true, listOf("Tidak", "Ya"), "Tidak"))
    },
    rows = { s, p -> s.births.map { Row(it.id, "Induk ${s.cattleName(it.motherCattleId)}",
        join(Rules.formatDate(it.date, p.dateFormat), it.calfCode, it.calfSex), it.motherCattleId, it.date) } },
    values = { s, id ->
        s.births.firstOrNull { it.id == id }?.let {
            mapOf("cattleId" to "${it.motherCattleId}", "date" to it.date, "calfCode" to it.calfCode, "calfSex" to it.calfSex,
                "birthWeightKg" to num(it.birthWeightKg), "motherCondition" to it.motherCondition,
                "calfCondition" to it.calfCondition, "assistance" to it.assistance, "notes" to it.notes, "addCalf" to "Tidak")
        } ?: emptyMap()
    },
    save = { repo, id, v, _ ->
        repo.db.tx {
            val item = BirthRecord(id, v.id("cattleId")!!, v.s("date"), v.s("calfCode"), v.s("calfSex"), v.d("birthWeightKg"),
                v.s("motherCondition"), v.s("calfCondition"), v.s("assistance"), v.s("notes"))
            if (id == 0L) repo.db.births().insert(item) else repo.db.births().update(item)
            if (v.s("addCalf") == "Ya") {
                require(item.calfCode.isNotBlank() && item.calfSex.isNotBlank()) { "Isi kode dan jenis kelamin anak." }
                require(repo.db.cattle().all().none { it.code.equals(item.calfCode, true) }) { "Kode anak sudah dipakai." }
                repo.db.cattle().insert(Cattle(code = item.calfCode, sex = item.calfSex, birthDate = item.date, origin = "Lahir di kandang"))
            }
        }
    },
    delete = { repo, id -> repo.db.births().all().firstOrNull { it.id == id }?.let { repo.db.births().delete(it) } },
)

private const val VET = "Catatan ini bukan pengganti dokter hewan. Obat dan dosis hanya sesuai arahan dokter hewan."

private val healthModule = crud(
    "health", "Kesehatan",
    { listOf(cattleField, dateField("Tanggal perawatan"), Field("complaint", "Gejala/keluhan", Kind.MULTI, true),
        Field("assessment", "Diagnosis/catatan petugas", Kind.MULTI), Field("action", "Tindakan"), Field("medicine", "Obat"),
        Field("doseInstruction", "Dosis (sesuai arahan dokter hewan)"), Field("followUpDate", "Jadwal kontrol", Kind.DATE),
        Field("officer", "Petugas"), notesField) },
    { it.healths }, { it.id }, { it.healths() },
    { r, s, p -> Row(r.id, s.cattleName(r.cattleId), join(Rules.formatDate(r.date, p.dateFormat), r.complaint), r.cattleId, r.date) },
    { mapOf("cattleId" to "${it.cattleId}", "date" to it.date, "complaint" to it.complaint, "assessment" to it.assessment,
        "action" to it.action, "medicine" to it.medicine, "doseInstruction" to it.doseInstruction,
        "followUpDate" to it.followUpDate, "officer" to it.officer, "notes" to it.notes) },
    { id, v, _ -> HealthRecord(id, v.id("cattleId")!!, v.s("date"), v.s("complaint"), v.s("assessment"), v.s("action"),
        v.s("medicine"), v.s("doseInstruction"), v.s("followUpDate"), v.s("officer"), v.s("notes")) },
    note = VET,
)

private val vaccineModule = crud(
    "vaccine", "Vaksin & Obat Cacing",
    { listOf(cattleField, dateField("Tanggal pemberian"), Field("kind", "Jenis", Kind.CHOICE, true, listOf("Vaksin", "Obat cacing"), "Vaksin"),
        Field("vaccineName", "Nama vaksin/obat", required = true), Field("nextDate", "Jadwal berikutnya", Kind.DATE), notesField) },
    { it.vaccinations }, { it.id }, { it.vaccinations() },
    { r, s, p -> Row(r.id, "${r.kind} ${r.vaccineName}", join(s.cattleName(r.cattleId), Rules.formatDate(r.date, p.dateFormat)), r.cattleId, r.date) },
    { mapOf("cattleId" to "${it.cattleId}", "date" to it.date, "kind" to it.kind, "vaccineName" to it.vaccineName, "nextDate" to it.nextDate, "notes" to it.notes) },
    { id, v, _ -> Vaccination(id, v.id("cattleId")!!, v.s("date"), v.s("kind"), v.s("vaccineName"), v.s("nextDate"), v.s("notes")) },
    note = VET,
)

private val feedTypeModule = crud(
    "feedtype", "Jenis Pakan",
    { listOf(Field("name", "Nama pakan", required = true),
        Field("category", "Kategori", Kind.CHOICE, true, listOf("Hijauan", "Konsentrat", "Mineral", "Lainnya"), "Hijauan"),
        Field("unit", "Satuan", Kind.CHOICE, true, listOf("kg", "ikat", "karung", "liter"), it.feedUnit)) },
    { it.feedTypes }, { it.id }, { it.feedTypes() },
    { r, s, _ -> Row(r.id, r.name, join(r.category, "Stok ${Rules.number(s.feedStocks.firstOrNull { it.feedTypeId == r.id }?.quantity ?: 0.0)} ${r.unit}")) },
    { mapOf("name" to it.name, "category" to it.category, "unit" to it.unit) },
    { id, v, _ -> FeedType(id, v.s("name"), v.s("unit"), v.s("category")) },
)

private val feedLogModule = Module(
    "feedlog", "Pemberian Pakan",
    fields = { listOf(dateField(), Field("feedTypeId", "Jenis pakan", Kind.FEED, true),
        Field("quantity", "Jumlah", Kind.DECIMAL, true), optionalCattle, notesField) },
    rows = { s, p -> s.feedLogs.map { l -> Row(l.id,
        "${s.feedTypes.firstOrNull { it.id == l.feedTypeId }?.name} ${Rules.number(l.quantity)} ${l.unit}",
        join(Rules.formatDate(l.date, p.dateFormat), s.cattleName(l.cattleId)), l.cattleId, l.date) } },
    values = { s, id -> s.feedLogs.firstOrNull { it.id == id }?.let {
        mapOf("date" to it.date, "feedTypeId" to "${it.feedTypeId}", "quantity" to num(it.quantity),
            "cattleId" to it.cattleId?.toString().orEmpty(), "notes" to it.notes) } ?: emptyMap() },
    save = { repo, id, v, _ ->
        val type = repo.db.feedTypes().all().first { it.id == v.id("feedTypeId") }
        val quantity = v.d("quantity")!!
        require(quantity > 0) { "Jumlah harus lebih dari 0." }
        repo.saveFeedLog(FeedLog(id, v.s("date"), type.id, quantity, type.unit, v.id("cattleId"), v.s("notes")))
    },
    delete = { repo, id -> repo.db.feedLogs().all().firstOrNull { it.id == id }?.let { repo.deleteFeedLog(it) } },
    note = "Pemberian pakan otomatis mengurangi stok.",
)

private val feedBuyModule = Module(
    "feedbuy", "Pembelian Pakan",
    fields = { listOf(dateField("Tanggal beli"), Field("feedTypeId", "Jenis pakan", Kind.FEED, true),
        Field("quantity", "Jumlah", Kind.DECIMAL, true), Field("price", "Total harga (Rp)", Kind.MONEY, true),
        Field("method", "Pembayaran", Kind.CHOICE, true, payments, "Tunai"), notesField) },
    rows = { s, p -> s.txns.filter { it.category == "Pakan" && it.type == "Pengeluaran" }.map {
        Row(it.id, Rules.rupiah(it.amountRupiah), join(Rules.formatDate(it.date, p.dateFormat), it.description), null, it.date) } },
    values = { _, _ -> emptyMap() },
    save = { repo, _, v, _ ->
        val quantity = v.d("quantity")!!
        require(quantity > 0) { "Jumlah harus lebih dari 0." }
        repo.buyFeed(v.id("feedTypeId")!!, quantity, Rules.parseMoney(v.s("price"))!!, v.s("date"), v.s("method"), v.s("notes"))
    },
    delete = null,
    note = "Pembelian menambah stok dan tercatat sebagai pengeluaran. Bila salah, koreksi di Koreksi Stok dan Keuangan.",
)

private val stockModule = Module(
    "stock", "Koreksi Stok",
    fields = { listOf(Field("feedTypeId", "Jenis pakan", Kind.FEED, true), Field("quantity", "Stok sebenarnya saat ini", Kind.DECIMAL, true)) },
    rows = { s, _ -> s.feedStocks.map { st -> Row(st.id, s.feedTypes.firstOrNull { it.id == st.feedTypeId }?.name.orEmpty(),
        "${Rules.number(st.quantity)} ${st.unit}") } },
    values = { s, id -> s.feedStocks.firstOrNull { it.id == id }?.let {
        mapOf("feedTypeId" to "${it.feedTypeId}", "quantity" to num(it.quantity)) } ?: emptyMap() },
    save = { repo, _, v, _ ->
        val quantity = v.d("quantity")!!
        require(quantity >= 0) { "Stok tidak boleh negatif." }
        val typeId = v.id("feedTypeId")!!
        val current = repo.db.feedStocks().all().firstOrNull { it.feedTypeId == typeId }?.quantity ?: 0.0
        repo.db.tx { repo.adjustStock(typeId, quantity - current) }
    },
    delete = null,
)

private val financeModule = crud(
    "finance", "Keuangan",
    { listOf(dateField(), Field("type", "Jenis", Kind.CHOICE, true, listOf("Pemasukan", "Pengeluaran"), "Pengeluaran"),
        Field("category", "Kategori", Kind.CHOICE, true, listOf("Penjualan sapi", "Pembelian sapi", "Pakan", "Kesehatan", "IB/Kawin", "Tenaga kerja", "Perawatan kandang", "Lainnya"), "Lainnya"),
        Field("amountRupiah", "Nominal (Rp)", Kind.MONEY, true), Field("paymentMethod", "Metode pembayaran", Kind.CHOICE, true, payments, "Tunai"),
        optionalCattle, Field("description", "Catatan", Kind.MULTI)) },
    { it.txns }, { it.id }, { it.txns() },
    { r, s, p -> Row(r.id, (if (r.type == "Pemasukan") "+ " else "- ") + Rules.rupiah(r.amountRupiah),
        join(Rules.formatDate(r.date, p.dateFormat), r.category, r.cattleId?.let { s.cattleName(it) }.orEmpty()), r.cattleId, r.date) },
    { mapOf("date" to it.date, "type" to it.type, "category" to it.category, "amountRupiah" to "${it.amountRupiah}",
        "paymentMethod" to it.paymentMethod, "cattleId" to it.cattleId?.toString().orEmpty(), "description" to it.description) },
    { id, v, _ -> Txn(id, v.s("date"), v.s("type"), v.s("category"), Rules.parseMoney(v.s("amountRupiah"))!!,
        v.s("paymentMethod"), v.s("description"), v.id("cattleId")) },
)

private val reminderModule = crud(
    "reminder", "Pengingat",
    { listOf(Field("title", "Judul", required = true), Field("dueDate", "Tanggal", Kind.DATE, true, default = today()),
        Field("type", "Jenis", Kind.CHOICE, true, listOf("Timbang", "Birahi", "IB", "Periksa bunting", "Kelahiran", "Vaksin", "Obat cacing", "Kontrol", "Pakan", "Lainnya"), "Timbang"),
        optionalCattle, Field("repeatDays", "Ulangi setiap (hari), 0 = sekali", Kind.INTEGER, default = "0"),
        Field("isEnabled", "Aktif?", Kind.CHOICE, true, listOf("Ya", "Tidak"), "Ya"), notesField) },
    { it.reminders }, { it.id }, { it.reminders() },
    { r, s, p -> Row(r.id, r.title, join(Rules.formatDate(r.dueDate, p.dateFormat), r.type, s.cattleName(r.cattleId), if (r.isEnabled) "Aktif" else "Nonaktif"), r.cattleId, r.dueDate) },
    { mapOf("title" to it.title, "dueDate" to it.dueDate, "type" to it.type, "cattleId" to it.cattleId?.toString().orEmpty(),
        "repeatDays" to "${it.repeatDays}", "isEnabled" to if (it.isEnabled) "Ya" else "Tidak", "notes" to it.notes) },
    { id, v, _ -> Reminder(id, v.s("title"), v.s("dueDate"), v.id("cattleId"), v.s("type"),
        v.s("repeatDays").toIntOrNull() ?: 0, v.s("isEnabled") == "Ya", v.s("notes")) },
)

private val profileModule = Module(
    "profile", "Profil Peternakan",
    fields = { listOf(Field("farmName", "Nama peternakan/kandang", required = true), Field("ownerName", "Nama peternak"),
        Field("address", "Alamat", Kind.MULTI), Field("phone", "Telepon")) },
    rows = { _, _ -> emptyList() },
    values = { s, _ -> s.profile?.let { mapOf("farmName" to it.farmName, "ownerName" to it.ownerName, "address" to it.address, "phone" to it.phone) } ?: emptyMap() },
    save = { repo, _, v, _ -> repo.db.profile().save(FarmProfile(1, v.s("farmName"), v.s("ownerName"), v.s("address"), v.s("phone"),
        repo.db.profile().get()?.createdAt ?: Instant.now().toString())) },
    delete = null,
)

val MODULES: Map<String, Module> = listOf(cattleModule, weightModule, heatModule, breedingModule, pregnancyModule, birthModule,
    healthModule, vaccineModule, feedTypeModule, feedLogModule, feedBuyModule, stockModule, financeModule, reminderModule, profileModule)
    .associateBy { it.key }

/** Mengembalikan pesan kesalahan pertama, atau null bila formulir sah. */
fun validate(fields: List<Field>, v: Map<String, String>): String? {
    for (f in fields) {
        val value = v[f.key]?.trim().orEmpty()
        if (value.isEmpty()) {
            if (f.required) return "${f.label} wajib diisi."
            continue
        }
        val valid = when (f.kind) {
            Kind.DATE -> Rules.parseDate(value) != null
            Kind.DECIMAL -> (Rules.parseDecimal(value) ?: -1.0) >= 0
            Kind.INTEGER -> (value.toIntOrNull() ?: -1) in 0..3650
            Kind.MONEY -> Rules.parseMoney(value) != null
            else -> true
        }
        if (!valid) return "${f.label} tidak valid."
    }
    return null
}
