package id.kandangku.pro.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant

object Backup {
    private const val APP = "KandangKuPro"
    private const val VERSION = 1

    fun photoDir(context: Context) = File(context.filesDir, "photos").apply { mkdirs() }

    fun export(context: Context, db: AppDatabase): String {
        val tables = JSONObject()
        val sql = db.openHelper.writableDatabase
        db.tx {
            for (table in AppDatabase.TABLES) {
                val rows = JSONArray()
                sql.query("SELECT * FROM `$table`").use { c ->
                    while (c.moveToNext()) {
                        val row = JSONObject()
                        for (i in 0 until c.columnCount) row.put(c.getColumnName(i), when (c.getType(i)) {
                            Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                            Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                            Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                            else -> c.getString(i)
                        })
                        rows.put(row)
                    }
                }
                tables.put(table, rows)
            }
        }
        val photos = JSONObject()
        photoDir(context).listFiles()?.forEach { photos.put(it.name, Base64.encodeToString(it.readBytes(), Base64.NO_WRAP)) }
        return JSONObject().put("app", APP).put("version", VERSION).put("exportedAt", Instant.now().toString())
            .put("tables", tables).put("photos", photos).toString()
    }

    /** Memeriksa berkas; mengembalikan ringkasan untuk dialog konfirmasi. */
    fun inspect(text: String): String {
        val root = runCatching { JSONObject(text) }.getOrNull()
        require(root != null && root.optString("app") == APP) { "Berkas bukan cadangan KandangKu Pro." }
        require(root.optInt("version") == VERSION) { "Versi cadangan tidak didukung." }
        val tables = root.getJSONObject("tables")
        AppDatabase.TABLES.forEach { require(tables.has(it)) { "Cadangan tidak lengkap (tabel $it)." } }
        return "Dibuat: ${root.optString("exportedAt").take(10)}\nSapi: ${tables.getJSONArray("cattle").length()} ekor\n" +
            "Transaksi: ${tables.getJSONArray("financial_transactions").length()}"
    }

    /** Mengganti seluruh data. Cadangan pengaman data lama ditulis lebih dulu. */
    fun restore(context: Context, db: AppDatabase, text: String) {
        inspect(text)
        File(context.filesDir, "sebelum-restore.json").writeText(export(context, db))
        val root = JSONObject(text)
        val tables = root.getJSONObject("tables")
        val sql = db.openHelper.writableDatabase
        db.tx {
            AppDatabase.TABLES.asReversed().forEach { sql.execSQL("DELETE FROM `$it`") }
            for (table in AppDatabase.TABLES) {
                val rows = tables.getJSONArray(table)
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    val values = ContentValues()
                    for (key in row.keys()) {
                        require(key.matches(Regex("[A-Za-z]+"))) { "Kolom tidak dikenal." }
                        when (val v = row.get(key)) {
                            JSONObject.NULL -> values.putNull(key)
                            is Int -> values.put(key, v)
                            is Long -> values.put(key, v)
                            is Number -> values.put(key, v.toDouble())
                            else -> values.put(key, v.toString())
                        }
                    }
                    sql.insert(table, SQLiteDatabase.CONFLICT_ABORT, values)
                }
            }
        }
        val photos = root.optJSONObject("photos") ?: return
        for (name in photos.keys()) {
            File(photoDir(context), File(name).name).writeBytes(Base64.decode(photos.getString(name), Base64.NO_WRAP))
        }
    }

    fun clearAll(context: Context, db: AppDatabase) {
        val sql = db.openHelper.writableDatabase
        db.tx { AppDatabase.TABLES.asReversed().forEach { sql.execSQL("DELETE FROM `$it`") } }
        photoDir(context).listFiles()?.forEach { it.delete() }
    }
}
