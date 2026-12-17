package id.kandangku.pro.data

import android.content.Context
import id.kandangku.pro.domain.Rules

data class AppSettings(
    val theme: String = "Sistem",
    val dateFormat: String = "dd MMM yyyy",
    val feedUnit: String = "kg",
    val notifications: Boolean = true,
    val cycleDays: Int = Rules.DEFAULT_CYCLE_DAYS,
    val gestationDays: Int = Rules.DEFAULT_GESTATION_DAYS,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("pengaturan", Context.MODE_PRIVATE)

    fun load() = AppSettings(
        prefs.getString("theme", "Sistem")!!,
        prefs.getString("dateFormat", "dd MMM yyyy")!!,
        prefs.getString("feedUnit", "kg")!!,
        prefs.getBoolean("notifications", true),
        prefs.getInt("cycleDays", Rules.DEFAULT_CYCLE_DAYS),
        prefs.getInt("gestationDays", Rules.DEFAULT_GESTATION_DAYS),
    )

    fun save(s: AppSettings) = prefs.edit()
        .putString("theme", s.theme).putString("dateFormat", s.dateFormat).putString("feedUnit", s.feedUnit)
        .putBoolean("notifications", s.notifications)
        .putInt("cycleDays", s.cycleDays).putInt("gestationDays", s.gestationDays).apply()
}
