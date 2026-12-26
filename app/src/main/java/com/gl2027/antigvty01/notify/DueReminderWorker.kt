package com.gl2027.antigvty01.notify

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
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.gl2027.antigvty01.MainActivity
import com.gl2027.antigvty01.R
import com.gl2027.antigvty01.data.db.AppDatabase
import com.gl2027.antigvty01.data.model.BondDueEntity
import java.util.Calendar
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val CHANNEL_DUES = "bond_due_reminders"
    const val CHANNEL_EOD = "bond_eod_summary"
    private const val EOD_WORK_NAME = "gl2027_eod_summary"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val dueCh = NotificationChannel(
                CHANNEL_DUES,
                context.getString(R.string.notification_channel_dues),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a customer's temporary bond payment is due"
            }
            val eodCh = NotificationChannel(
                CHANNEL_EOD,
                context.getString(R.string.notification_channel_eod),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily evening summary of unpaid bonds"
            }
            nm.createNotificationChannel(dueCh)
            nm.createNotificationChannel(eodCh)
        }
    }

    fun scheduleDueReminder(context: Context, dueId: Long, dueAtMs: Long) {
        val delayMs = (dueAtMs - System.currentTimeMillis()).coerceAtLeast(10_000L)
        val input = Data.Builder().putLong("due_id", dueId).build()
        val req = OneTimeWorkRequestBuilder<DueReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .addTag("due_$dueId")
            .build()
        WorkManager.getInstance(context).enqueue(req)
    }

    fun cancelDueReminder(context: Context, dueId: Long) {
        WorkManager.getInstance(context).cancelAllWorkByTag("due_$dueId")
    }

    fun scheduleDailyEodSummary(context: Context, hour: Int = 19, minute: Int = 0, enabled: Boolean = true) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(EOD_WORK_NAME)
            return
        }
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
        }
        val initialDelay = target.timeInMillis - now.timeInMillis
        val req = PeriodicWorkRequestBuilder<EodSummaryWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniquePeriodicWork(EOD_WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun buildMainPendingIntent(context: Context, targetTab: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", targetTab)
        }
        return PendingIntent.getActivity(
            context,
            targetTab.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class DueReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val dueId = inputData.getLong("due_id", -1L)
        if (dueId <= 0L) return Result.success()
        val due: BondDueEntity = AppDatabase.getInstance(applicationContext).bondDueDao().getById(dueId)
            ?: return Result.success()
        if (due.isPaid) return Result.success()

        if (!ReminderScheduler.canPostNotifications(applicationContext)) return Result.success()
        ReminderScheduler.createChannels(applicationContext)

        val notif = NotificationCompat.Builder(applicationContext, ReminderScheduler.CHANNEL_DUES)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Bond Due: ${due.customerName} — ₹${due.balance.toInt()}")
            .setContentText("${due.bondType}${if (due.note.isNotBlank()) " • ${due.note}" else ""} pending.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(ReminderScheduler.buildMainPendingIntent(applicationContext, "dues"))
            .build()

        NotificationManagerCompat.from(applicationContext).notify(dueId.toInt(), notif)
        return Result.success()
    }
}

class EodSummaryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val pending = AppDatabase.getInstance(applicationContext).bondDueDao().getPendingNow()
        if (pending.isEmpty()) return Result.success()
        if (!ReminderScheduler.canPostNotifications(applicationContext)) return Result.success()
        ReminderScheduler.createChannels(applicationContext)

        val total = pending.sumOf { it.balance }.toInt()
        val names = pending.take(3).joinToString(", ") { "${it.customerName} (₹${it.balance.toInt()})" }
        val extra = if (pending.size > 3) " +${pending.size - 3} more" else ""

        val notif = NotificationCompat.Builder(applicationContext, ReminderScheduler.CHANNEL_EOD)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("${pending.size} Bond Dues Pending (₹$total)")
            .setContentText("$names$extra")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Pending today: $names$extra. Tap to remind on WhatsApp or mark paid."))
            .setAutoCancel(true)
            .setContentIntent(ReminderScheduler.buildMainPendingIntent(applicationContext, "dues"))
            .build()

        NotificationManagerCompat.from(applicationContext).notify(99001, notif)
        return Result.success()
    }
}
