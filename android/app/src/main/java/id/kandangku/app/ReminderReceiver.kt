package id.kandangku.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDate
import java.time.ZoneId

object ReminderScheduler {
    private const val CHANNEL_ID = "kandangku_jadwal"

    fun cancelRecord(context: Context, recordId: Long) {
        val alarm = context.getSystemService(AlarmManager::class.java)
        repeat(4) { index ->
            val intent = Intent(context, ReminderReceiver::class.java)
            val pending = PendingIntent.getBroadcast(
                context, recordId.toInt() * 10 + index, intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            ) ?: return@repeat
            alarm.cancel(pending)
            pending.cancel()
        }
    }

    fun schedule(context: Context, date: LocalDate, title: String, message: String, requestCode: Int) {
        val trigger = date.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (trigger <= System.currentTimeMillis()) return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("title", title); putExtra("message", message)
        }
        val pending = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarm = context.getSystemService(AlarmManager::class.java)
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
    }

    fun scheduleRecord(context: Context, record: FarmRecord) {
        cancelRecord(context, record.id)
        val date = runCatching { LocalDate.parse(record.date) }.getOrNull() ?: return
        val reproductiveData = KandangDatabase(context).use { db ->
            val cowId = record.cowId
            Triple(
                cowId?.let { db.cow(it)?.name } ?: "Kandang",
                cowId?.let { db.recordsForCow(it, "Kebuntingan").maxByOrNull { entry -> entry.date } },
                cowId?.let { db.recordsForCow(it, "IB").maxByOrNull { entry -> entry.date } }
            )
        }
        val cowName = reproductiveData.first
        val latestCheck = reproductiveData.second
        val latestIb = reproductiveData.third
        val currentCheck = latestCheck?.takeIf { it.date >= record.date }
        val reminders = when (record.module) {
            "Birahi" -> {
                val next = CattleMath.nextHeat(date)
                listOf(
                    next to "Perkiraan birahi $cowName",
                    next.minusDays(3) to "Birahi diperkirakan 3 hari lagi: $cowName"
                )
            }
            "IB" -> when {
                latestIb?.id != record.id -> emptyList()
                currentCheck?.category == "Tidak bunting" -> emptyList()
                else -> {
                    val due = if (currentCheck?.category == "Bunting") {
                        Regex("Tanggal perkiraan lahir: (\\d{4}-\\d{2}-\\d{2})")
                            .find(currentCheck.details)?.groupValues?.getOrNull(1)
                            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                            ?: CattleMath.dueDate(date)
                    } else CattleMath.dueDate(date)
                    buildList {
                        if (currentCheck == null) add(date.plusDays(35) to "Periksa kebuntingan $cowName")
                        add(due.minusDays(14) to "Persiapan kelahiran $cowName")
                        add(due to "Perkiraan kelahiran $cowName")
                    }
                }
            }
            "Kebuntingan" -> {
                if (record.category != "Bunting" || latestIb != null) emptyList()
                else {
                    val due = Regex("Tanggal perkiraan lahir: (\\d{4}-\\d{2}-\\d{2})")
                        .find(record.details)?.groupValues?.getOrNull(1)
                        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    listOfNotNull(
                        due?.minusDays(14)?.let { it to "Persiapan kelahiran $cowName" },
                        due?.let { it to "Perkiraan kelahiran $cowName" }
                    )
                }
            }
            "Kelahiran" -> listOf(date to "Perkiraan kelahiran $cowName")
            "Kesehatan" -> {
                val nextDate = Regex("Pengingat berikutnya \\(YYYY-MM-DD\\): (\\d{4}-\\d{2}-\\d{2})")
                    .find(record.details)?.groupValues?.getOrNull(1)
                    ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                listOfNotNull(date to "Jadwal kesehatan: $cowName",
                    nextDate?.let { it to "Jadwal pengobatan: $cowName" })
            }
            "Pertumbuhan" -> listOf(date to "Jadwal penimbangan: $cowName")
            else -> emptyList()
        }
        reminders.forEachIndexed { index, (whenDate, title) ->
            schedule(context, whenDate, title, "Catatan: ${record.details}", record.id.toInt() * 10 + index)
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Pengingat KandangKu", NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Jadwal kegiatan dan kesehatan ternak" }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    fun notify(context: Context, title: String, message: String, id: Int) {
        ensureChannel(context)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.app.Notification.Builder(context, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            android.app.Notification.Builder(context)
        }
        val notification = builder
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(id, notification)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.notify(
            context,
            intent.getStringExtra("title") ?: "Pengingat KandangKu",
            intent.getStringExtra("message") ?: "Ada kegiatan terjadwal.",
            intent.hashCode()
        )
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        KandangDatabase(context).use { db -> db.records().forEach { ReminderScheduler.scheduleRecord(context, it) } }
    }
}
