package id.kandangku.pro

import android.app.Application
import id.kandangku.pro.data.AppDatabase
import id.kandangku.pro.data.Repository
import id.kandangku.pro.data.SettingsStore
import id.kandangku.pro.notif.ReminderWorker

class App : Application() {
    val repository by lazy { Repository(AppDatabase.get(this)) }
    val settings by lazy { SettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        ReminderWorker.schedule(this)
    }
}
