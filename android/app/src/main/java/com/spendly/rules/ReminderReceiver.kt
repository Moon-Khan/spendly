package com.spendly.rules

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.spendly.MainActivity
import com.spendly.R
import com.spendly.db.SpendlyDb

/** At 11 pm: one reminder if any payment still needs a reason, none if everything is labelled. */
class ReminderReceiver : BroadcastReceiver() {
  override fun onReceive(ctx: Context, intent: Intent) {
    schedule(ctx) // the next evening
    val pending = goAsync()
    SpendlyDb.io.execute {
      try {
        Reminder.title(SpendlyDb.get(ctx).dao().unlabelledCount())?.let { notify(ctx, it) }
      } finally {
        pending.finish()
      }
    }
  }

  companion object {
    private const val CHANNEL = "evening_reminder"
    private const val ID = -23

    /** Sets the alarm for the next 11 pm. Safe to call often: it replaces the previous one. */
    fun schedule(ctx: Context) {
      val pi = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
      val am = ctx.getSystemService(AlarmManager::class.java)
      val at = Reminder.nextAt(System.currentTimeMillis())
      // An inexact alarm may be hours late. Exact needs no permission before Android 12; after, only if the user allowed it.
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
      } else {
        am.setWindow(AlarmManager.RTC_WAKEUP, at, 15 * 60 * 1000L, pi)
      }
    }

    private fun notify(ctx: Context, title: String) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        ctx.getSystemService(NotificationManager::class.java)
          .createNotificationChannel(NotificationChannel(CHANNEL, "Evening reminder", NotificationManager.IMPORTANCE_DEFAULT))
      }
      val open = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
      val n = NotificationCompat.Builder(ctx, CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_spendly)
      .setColor(0xFF059669.toInt()) // app accent
        .setContentTitle(title)
        .setContentText("Open Spendly to add what they were for")
        .setContentIntent(open)
        .setAutoCancel(true)
        .build()
      try {
        NotificationManagerCompat.from(ctx).notify(ID, n)
      } catch (e: SecurityException) {
        // Notifications not allowed; nothing else to do.
      }
    }
  }
}
