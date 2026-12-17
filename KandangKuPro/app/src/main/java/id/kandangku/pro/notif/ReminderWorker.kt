package id.kandangku.pro.notif

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import id.kandangku.pro.App
import id.kandangku.pro.MainActivity
import id.kandangku.pro.R
import id.kandangku.pro.domain.Agenda
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/** Berjalan berkala; mengirim paling banyak satu ringkasan per hari mulai pukul 06.00. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        if (!app.settings.load().notifications || LocalTime.now().hour < 6) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) return Result.success()

        val prefs = app.getSharedPreferences("notifikasi", Context.MODE_PRIVATE)
        val today = LocalDate.now()
        if (prefs.getString("last", "") == today.toString()) return Result.success()
        val due = Agenda.build(app.repository.load())
            .filter { it.date == today.toString() || it.date == today.plusDays(1).toString() }
        if (due.isEmpty()) return Result.success()

        val manager = app.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("agenda", "Agenda kandang", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val lines = due.joinToString("\n") { (if (it.date == today.toString()) "Hari ini - " else "Besok - ") + it.title }
        val note = NotificationCompat.Builder(app, "agenda")
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("${due.size} agenda kandang")
            .setContentText(due.first().title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines))
            .setContentIntent(open).setAutoCancel(true).build()
        NotificationManagerCompat.from(app).notify(1, note)
        prefs.edit().putString("last", today.toString()).apply()
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "pengingat", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ReminderWorker>(3, TimeUnit.HOURS).build(),
            )
        }
    }
}
