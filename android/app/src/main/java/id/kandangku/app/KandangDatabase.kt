package id.kandangku.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

data class Cow(
    val id: Long,
    val tag: String,
    val name: String,
    val sex: String,
    val breed: String,
    val birthDate: String,
    val weight: Double,
    val origin: String,
    val purchasePrice: Long,
    val program: String,
    val healthNotes: String
)

data class FarmRecord(
    val id: Long,
    val module: String,
    val cowId: Long?,
    val date: String,
    val category: String,
    val details: String,
    val amount: Double
)

class KandangDatabase(context: Context) :
    SQLiteOpenHelper(context, "kandangku.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE cattle(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                tag TEXT NOT NULL UNIQUE,
                name TEXT NOT NULL,
                sex TEXT NOT NULL,
                breed TEXT NOT NULL DEFAULT '',
                birth_date TEXT NOT NULL DEFAULT '',
                weight REAL NOT NULL DEFAULT 0,
                origin TEXT NOT NULL DEFAULT '',
                purchase_price INTEGER NOT NULL DEFAULT 0,
                program TEXT NOT NULL DEFAULT 'Breeding',
                health_notes TEXT NOT NULL DEFAULT ''
            )""".trimIndent()
        )
        db.execSQL(
            """CREATE TABLE records(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                module TEXT NOT NULL,
                cow_id INTEGER,
                date TEXT NOT NULL,
                category TEXT NOT NULL,
                details TEXT NOT NULL DEFAULT '',
                amount REAL NOT NULL DEFAULT 0,
                FOREIGN KEY(cow_id) REFERENCES cattle(id) ON DELETE SET NULL
            )""".trimIndent()
        )
        db.execSQL("CREATE INDEX records_date_idx ON records(date)")
        db.execSQL("CREATE INDEX records_cow_idx ON records(cow_id, module)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun addCow(values: ContentValues): Long = writableDatabase.insertOrThrow("cattle", null, values)

    fun updateCow(id: Long, values: ContentValues): Int =
        writableDatabase.update("cattle", values, "id=?", arrayOf(id.toString()))

    fun deleteCow(id: Long) {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete("records", "cow_id=?", arrayOf(id.toString()))
            writableDatabase.delete("cattle", "id=?", arrayOf(id.toString()))
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun cows(): List<Cow> = readableDatabase.rawQuery(
        "SELECT id,tag,name,sex,breed,birth_date,weight,origin,purchase_price,program,health_notes FROM cattle ORDER BY tag",
        null
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) add(
                Cow(
                    cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                    cursor.getString(3), cursor.getString(4), cursor.getString(5),
                    cursor.getDouble(6), cursor.getString(7), cursor.getLong(8),
                    cursor.getString(9), cursor.getString(10)
                )
            )
        }
    }

    fun cow(id: Long): Cow? = cows().firstOrNull { it.id == id }

    fun addRecord(record: FarmRecord): Long {
        val values = ContentValues().apply {
            put("module", record.module)
            if (record.cowId == null) putNull("cow_id") else put("cow_id", record.cowId)
            put("date", record.date)
            put("category", record.category)
            put("details", record.details)
            put("amount", record.amount)
        }
        return writableDatabase.insertOrThrow("records", null, values)
    }

    fun updateRecord(id: Long, record: FarmRecord): Int {
        val values = ContentValues().apply {
            put("module", record.module)
            if (record.cowId == null) putNull("cow_id") else put("cow_id", record.cowId)
            put("date", record.date)
            put("category", record.category)
            put("details", record.details)
            put("amount", record.amount)
        }
        return writableDatabase.update("records", values, "id=?", arrayOf(id.toString()))
    }

    fun deleteRecord(id: Long): Int =
        writableDatabase.delete("records", "id=?", arrayOf(id.toString()))

    fun records(module: String? = null): List<FarmRecord> {
        val where = if (module == null) "" else "WHERE module=?"
        val args = if (module == null) null else arrayOf(module)
        return readableDatabase.rawQuery(
            "SELECT id,module,cow_id,date,category,details,amount FROM records $where ORDER BY date DESC,id DESC",
            args
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(
                    FarmRecord(
                        cursor.getLong(0), cursor.getString(1),
                        if (cursor.isNull(2)) null else cursor.getLong(2),
                        cursor.getString(3), cursor.getString(4), cursor.getString(5),
                        cursor.getDouble(6)
                    )
                )
            }
        }
    }

    fun recordsForCow(cowId: Long, module: String): List<FarmRecord> =
        records(module).filter { it.cowId == cowId }

    fun databaseBackup(): String {
        val result = JSONObject()
        val cowArray = JSONArray()
        cows().forEach { cow ->
            cowArray.put(JSONObject().apply {
                put("tag", cow.tag); put("name", cow.name); put("sex", cow.sex)
                put("breed", cow.breed); put("birthDate", cow.birthDate)
                put("weight", cow.weight); put("origin", cow.origin)
                put("purchasePrice", cow.purchasePrice); put("program", cow.program)
                put("healthNotes", cow.healthNotes)
            })
        }
        val recordArray = JSONArray()
        records().forEach { record ->
            recordArray.put(JSONObject().apply {
                put("module", record.module)
                put("cowTag", record.cowId?.let { cow(it)?.tag })
                put("date", record.date); put("category", record.category)
                put("details", record.details); put("amount", record.amount)
            })
        }
        result.put("version", 1)
        result.put("cattle", cowArray)
        result.put("records", recordArray)
        return result.toString(2)
    }

    fun restoreBackup(json: String) {
        val backup = JSONObject(json)
        require(backup.optInt("version") == 1) { "Versi file backup tidak didukung." }
        val cowArray = backup.getJSONArray("cattle")
        val recordArray = backup.getJSONArray("records")
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete("records", null, null)
            writableDatabase.delete("cattle", null, null)
            val ids = mutableMapOf<String, Long>()
            for (i in 0 until cowArray.length()) {
                val item = cowArray.getJSONObject(i)
                val values = ContentValues().apply {
                    put("tag", item.getString("tag")); put("name", item.getString("name"))
                    put("sex", item.getString("sex")); put("breed", item.optString("breed"))
                    put("birth_date", item.optString("birthDate")); put("weight", item.optDouble("weight"))
                    put("origin", item.optString("origin")); put("purchase_price", item.optLong("purchasePrice"))
                    put("program", item.optString("program", "Breeding"))
                    put("health_notes", item.optString("healthNotes"))
                }
                ids[item.getString("tag")] = writableDatabase.insertOrThrow("cattle", null, values)
            }
            for (i in 0 until recordArray.length()) {
                val item = recordArray.getJSONObject(i)
                val values = ContentValues().apply {
                    put("module", item.getString("module"))
                    val cowTag = item.optString("cowTag")
                    if (cowTag.isBlank() || cowTag == "null") putNull("cow_id")
                    else put("cow_id", ids[cowTag] ?: error("Data sapi $cowTag tidak ditemukan."))
                    put("date", item.getString("date")); put("category", item.getString("category"))
                    put("details", item.optString("details")); put("amount", item.optDouble("amount"))
                }
                writableDatabase.insertOrThrow("records", null, values)
            }
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }
}
