package com.spendly.reason

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.spendly.R
import com.spendly.db.Expense
import com.spendly.db.SpendlyDb
import com.spendly.db.Status
import java.util.Locale

/** The "kis liye?" notification: timing, showing, and saving the answer. */
object Prompter {
  private const val CHANNEL = "reason_prompts"
  const val KEY_REASON = "reason"
  const val EXTRA_EXPENSE_ID = "expenseId"
  const val EXTRA_LABEL = "label"

  private val main = Handler(Looper.getMainLooper())
  private var nextRun: Runnable? = null

  fun rupees(paisa: Long): String =
    if (paisa % 100 == 0L) String.format(Locale.US, "Rs. %,d", paisa / 100)
    else String.format(Locale.US, "Rs. %,.2f", paisa / 100.0)

  fun label(e: Expense) = "${rupees(e.amountPaisa)} to ${e.payee}"

  /**
   * Shows every prompt that is due, then sets a timer for the next one. Called after saving a
   * payment and when the listener (re)connects, so a prompt missed while Android had stopped
   * the service still appears.
   */
  fun showDue(ctx: Context) {
    val app = ctx.applicationContext
    SpendlyDb.io.execute {
      val dao = SpendlyDb.get(app).dao()
      dao.duePrompts(System.currentTimeMillis()).forEach { e ->
        ask(app, e)
        dao.clearPrompt(e.id)
      }
      val next = dao.nextPromptAt() ?: return@execute
      val wait = (next - System.currentTimeMillis()).coerceAtLeast(0)
      main.post {
        nextRun?.let { main.removeCallbacks(it) }
        nextRun = Runnable { showDue(app) }.also { main.postDelayed(it, wait) }
      }
    }
  }

  private fun ask(ctx: Context, e: Expense) {
    ensureChannel(ctx)
    val id = e.id.toInt()
    val label = label(e)

    // Speak: opens the voice box directly. Android 12+ blocks starting activities from a service or receiver.
    val speak = PendingIntent.getActivity(
      ctx, id,
      Intent(ctx, VoiceActivity::class.java)
        .putExtra(EXTRA_EXPENSE_ID, e.id)
        .putExtra(EXTRA_LABEL, label)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    // Type: inline reply, no screen opens. Must be mutable on Android 12+ so the typed text can be attached.
    val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
    val reply = PendingIntent.getBroadcast(
      ctx, id,
      Intent(ctx, ReasonReceiver::class.java).putExtra(EXTRA_EXPENSE_ID, e.id),
      PendingIntent.FLAG_UPDATE_CURRENT or mutable,
    )
    val input = RemoteInput.Builder(KEY_REASON).setLabel("e.g. ghar ka rashan").build()

    val n = NotificationCompat.Builder(ctx, CHANNEL)
      .setSmallIcon(R.drawable.ic_stat_spendly)
      .setContentTitle("$label, kis liye?")
      .setContentText("Speak or type the reason")
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .addAction(0, "Speak", speak)
      .addAction(NotificationCompat.Action.Builder(0, "Type", reply).addRemoteInput(input).build())
      .build()
    notify(ctx, id, n)
  }

  /** Saves a reason from either input, picks the category, and closes the prompt. Calls back on the db thread. */
  fun saveReason(ctx: Context, expenseId: Long, reason: String, onSaved: (category: String) -> Unit) {
    val app = ctx.applicationContext
    SpendlyDb.io.execute {
      val dao = SpendlyDb.get(app).dao()
      val cat = CategoryMatcher.match(reason, dao.categories().map { it.toDef() })
      dao.setReason(expenseId, reason.trim(), cat.id, Status.COMPLETE)
      onSaved(cat.name)
    }
  }

  /** Replaces the prompt with the result, which disappears by itself. Also stops the inline-reply spinner. */
  fun showSaved(ctx: Context, expenseId: Long, reason: String, category: String) {
    ensureChannel(ctx)
    val n = NotificationCompat.Builder(ctx, CHANNEL)
      .setSmallIcon(R.drawable.ic_stat_spendly)
      .setContentTitle("Saved: $category")
      .setContentText("“${reason.trim()}”")
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setTimeoutAfter(3000)
      .build()
    notify(ctx, expenseId.toInt(), n)
  }

  fun cancel(ctx: Context, expenseId: Long) = NotificationManagerCompat.from(ctx).cancel(expenseId.toInt())

  private fun notify(ctx: Context, id: Int, n: android.app.Notification) {
    try {
      NotificationManagerCompat.from(ctx).notify(id, n)
    } catch (e: SecurityException) {
      // Notifications not allowed (Android 13+); the expense stays saved as "No reason".
    }
  }

  private fun ensureChannel(ctx: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val nm = ctx.getSystemService(NotificationManager::class.java)
    if (nm.getNotificationChannel(CHANNEL) == null) {
      nm.createNotificationChannel(NotificationChannel(CHANNEL, "Kis liye? prompts", NotificationManager.IMPORTANCE_HIGH))
    }
  }
}
