package id.kandangku.pro.data

import androidx.room.InvalidationTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import java.time.Instant
import java.time.LocalDate

/** Seluruh data aplikasi; ukurannya kecil (1-100 ekor) sehingga aman dimuat sekaligus. */
data class Snapshot(
    val cattle: List<Cattle> = emptyList(),
    val weights: List<WeightRecord> = emptyList(),
    val heats: List<HeatRecord> = emptyList(),
    val breedings: List<BreedingRecord> = emptyList(),
    val pregnancies: List<PregnancyRecord> = emptyList(),
    val births: List<BirthRecord> = emptyList(),
    val healths: List<HealthRecord> = emptyList(),
    val vaccinations: List<Vaccination> = emptyList(),
    val feedTypes: List<FeedType> = emptyList(),
    val feedLogs: List<FeedLog> = emptyList(),
    val feedStocks: List<FeedStock> = emptyList(),
    val txns: List<Txn> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
    val profile: FarmProfile? = null,
) {
    fun cattleName(id: Long?): String = cattle.firstOrNull { it.id == id }
        ?.let { if (it.name.isBlank()) it.code else "${it.code} - ${it.name}" } ?: "Umum"
}

class Repository(val db: AppDatabase) {
    fun load() = Snapshot(
        db.cattle().all(), db.weights().all(), db.heats().all(), db.breedings().all(),
        db.pregnancies().all(), db.births().all(), db.healths().all(), db.vaccinations().all(),
        db.feedTypes().all(), db.feedLogs().all(), db.feedStocks().all(), db.txns().all(),
        db.reminders().all(), db.profile().get(),
    )

    fun observe(): Flow<Snapshot> = callbackFlow {
        val observer = object : InvalidationTracker.Observer(AppDatabase.TABLES.toTypedArray()) {
            override fun onInvalidated(tables: Set<String>) { trySend(Unit) }
        }
        db.invalidationTracker.addObserver(observer)
        trySend(Unit)
        awaitClose { db.invalidationTracker.removeObserver(observer) }
    }.conflate().map { load() }.flowOn(Dispatchers.IO)

    /** Menambah atau mengurangi stok satu jenis pakan. */
    fun adjustStock(feedTypeId: Long, delta: Double) {
        val type = db.feedTypes().all().firstOrNull { it.id == feedTypeId } ?: return
        val old = db.feedStocks().all().firstOrNull { it.feedTypeId == feedTypeId }
        val now = Instant.now().toString()
        val quantity = (old?.quantity ?: 0.0) + delta
        require(quantity >= -0.000001) { "Stok ${type.name} tidak cukup. Catat pembelian atau koreksi stok dahulu." }
        if (old == null) db.feedStocks().insert(FeedStock(feedTypeId = feedTypeId, quantity = quantity, unit = type.unit, updatedAt = now))
        else db.feedStocks().update(old.copy(quantity = quantity.coerceAtLeast(0.0), updatedAt = now))
    }

    fun saveFeedLog(log: FeedLog) = db.tx {
        val old = db.feedLogs().all().firstOrNull { it.id == log.id }
        if (old != null) adjustStock(old.feedTypeId, old.quantity)
        adjustStock(log.feedTypeId, -log.quantity)
        if (old == null) db.feedLogs().insert(log) else db.feedLogs().update(log)
    }

    fun deleteFeedLog(log: FeedLog) = db.tx {
        adjustStock(log.feedTypeId, log.quantity)
        db.feedLogs().delete(log)
    }

    fun buyFeed(feedTypeId: Long, quantity: Double, price: Long, date: String, method: String, notes: String) =
        db.tx {
            adjustStock(feedTypeId, quantity)
            val type = db.feedTypes().all().first { it.id == feedTypeId }
            db.txns().insert(Txn(date = date, type = "Pengeluaran", category = "Pakan", amountRupiah = price,
                paymentMethod = method, description = "Beli ${type.name} $quantity ${type.unit}. $notes".trim()))
        }

    fun hasHistory(id: Long): Boolean {
        val s = load()
        return s.weights.any { it.cattleId == id } || s.heats.any { it.cattleId == id } ||
            s.breedings.any { it.cattleId == id } || s.pregnancies.any { it.cattleId == id } ||
            s.births.any { it.motherCattleId == id } || s.healths.any { it.cattleId == id } ||
            s.vaccinations.any { it.cattleId == id } || s.feedLogs.any { it.cattleId == id } ||
            s.txns.any { it.cattleId == id } || s.reminders.any { it.cattleId == id }
    }

    /* ---------- Data contoh (kode diawali CTH-) ---------- */
    fun addSample() = db.tx {
        require(db.cattle().all().none { it.code.startsWith("CTH-") }) { "Data contoh sudah ada." }
        val today = LocalDate.now()
        fun d(days: Long) = today.plusDays(days).toString()
        val cow = db.cattle().insert(Cattle(code = "CTH-001", name = "Melati", breed = "Limousin", birthDate = d(-1100), birthDateEstimated = true))
        val bull = db.cattle().insert(Cattle(code = "CTH-002", name = "Jagur", breed = "PO", sex = "Jantan", birthDate = d(-700)))
        db.weights().insert(WeightRecord(cattleId = cow, date = d(-60), weightKg = 355.0))
        db.weights().insert(WeightRecord(cattleId = cow, date = d(-1), weightKg = 378.0))
        db.weights().insert(WeightRecord(cattleId = bull, date = d(-2), weightKg = 410.0))
        db.heats().insert(HeatRecord(cattleId = cow, date = d(-18), signs = "Gelisah, lendir bening", nextEstimate = d(3)))
        db.reminders().insert(Reminder(title = "Timbang rutin", dueDate = d(0), cattleId = bull, type = "Timbang", repeatDays = 30))
    }

    fun removeSample() = db.tx {
        val ids = db.cattle().all().filter { it.code.startsWith("CTH-") }.map { it.id }.toSet()
        db.weights().all().filter { it.cattleId in ids }.forEach { db.weights().delete(it) }
        db.heats().all().filter { it.cattleId in ids }.forEach { db.heats().delete(it) }
        db.breedings().all().filter { it.cattleId in ids }.forEach { db.breedings().delete(it) }
        db.pregnancies().all().filter { it.cattleId in ids }.forEach { db.pregnancies().delete(it) }
        db.births().all().filter { it.motherCattleId in ids }.forEach { db.births().delete(it) }
        db.healths().all().filter { it.cattleId in ids }.forEach { db.healths().delete(it) }
        db.vaccinations().all().filter { it.cattleId in ids }.forEach { db.vaccinations().delete(it) }
        db.feedLogs().all().filter { it.cattleId in ids }.forEach { deleteFeedLog(it) }
        db.txns().all().filter { it.cattleId in ids }.forEach { db.txns().delete(it) }
        db.reminders().all().filter { it.cattleId in ids }.forEach { db.reminders().delete(it) }
        db.cattle().all().filter { it.id in ids }.forEach { db.cattle().delete(it) }
    }
}
