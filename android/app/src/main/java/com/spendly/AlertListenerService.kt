package com.spendly

import android.app.Notification
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.spendly.db.Alert
import com.spendly.db.AlertResult
import com.spendly.db.Expense
import com.spendly.db.SpendlyDb
import com.spendly.parse.AlertParser
import com.spendly.parse.ParseResult
import com.spendly.db.Status
import com.spendly.reason.Prompter
import com.spendly.rules.Dedupe
import com.spendly.rules.ReminderReceiver

/** Receives every posted notification; keeps only those from the bank and SMS apps the user picked in setup. */
class AlertListenerService : NotificationListenerService() {

  /** Shows any "kis liye?" prompt missed while Android had stopped the service. */
  override fun onListenerConnected() {
    Prompter.showDue(this)
    // Runs after boot and whenever the service restarts, so the evening alarm is always set.
    ReminderReceiver.schedule(this)
    // Notifications already in the shade also tell setup which apps notify.
    activeNotifications?.forEach { Store.recordNotifier(this, it.packageName) }
  }

  override fun onNotificationPosted(sbn: StatusBarNotification) {
    Store.recordNotifier(this, sbn.packageName)
    if (sbn.packageName !in Store.chosenPackages(this)) return
    val n = sbn.notification
    // Group summaries only repeat their children ("3 new messages").
    if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
    val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
    val text = bodyText(n.extras)
    if (text.isBlank()) return
    save(sbn.packageName, sbn.key, title, text, sbn.postTime)
  }

  /** The newest message's text. SMS apps stack several messages in one notification. */
  private fun bodyText(e: Bundle): String {
    @Suppress("DEPRECATION")
    val messages = e.getParcelableArray(Notification.EXTRA_MESSAGES)
    if (!messages.isNullOrEmpty()) {
      val last = messages.last() as? Bundle
      last?.getCharSequence("text")?.let { return it.toString() }
    }
    return (
      e.getCharSequence(Notification.EXTRA_BIG_TEXT)
        ?: e.getCharSequence(Notification.EXTRA_TEXT)
        ?: e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.lastOrNull()
      )?.toString().orEmpty()
  }

  /** Last text per notification. Apps re-post an alert when updating it; a new payment is a new notification. */
  private val lastText = HashMap<String, String>()

  private fun save(pkg: String, key: String, title: String, text: String, postedAt: Long) {
    if (lastText[key] == text) return
    if (lastText.size > 200) lastText.clear()
    lastText[key] = text

    val ctx = applicationContext
    SpendlyDb.io.execute {
      val dao = SpendlyDb.get(ctx).dao()
      val now = System.currentTimeMillis()
      dao.deleteAlertsBefore(now - 30L * 24 * 60 * 60 * 1000)

      var result = AlertResult.IGNORED
      var expenseId: Long? = null
      var ask = false
      when (val p = AlertParser.parse(text)) {
        is ParseResult.Payment -> {
          val paidAt = p.paidAt ?: postedAt
          val base = Expense(
            amountPaisa = p.amountPaisa,
            mySharePaisa = p.amountPaisa,
            payee = p.payee,
            bank = p.bank,
            paidAt = paidAt,
            reference = p.reference,
            sourcePackage = pkg,
          )
          val decision = Dedupe.check(
            p.amountPaisa, p.bank, p.payee, p.reference, paidAt, pkg,
            sameReferenceId = p.reference?.let { dao.expenseIdByReference(it) },
            recent = dao.expensesBetween(paidAt - Dedupe.WINDOW_MS, paidAt + Dedupe.WINDOW_MS + 1),
          )
          result = AlertResult.SAVED
          expenseId = when (decision) {
            is Dedupe.Decision.SameReference -> decision.existingId.also { result = AlertResult.SAME_REFERENCE }
            is Dedupe.Decision.Duplicate -> dao.insertExpense(base.copy(status = Status.DUPLICATE))
            // Cash is never flagged or asked about: two equal withdrawals are both real and not spending.
            is Dedupe.Decision.FlagBoth if p.cash -> dao.insertExpense(base.copy(status = Status.CASH))
            Dedupe.Decision.New if p.cash -> dao.insertExpense(base.copy(status = Status.CASH))
            is Dedupe.Decision.FlagBoth -> {
              dao.setStatus(decision.existingId, Status.NEEDS_REVIEW)
              dao.insertExpense(base.copy(status = Status.NEEDS_REVIEW))
            }
            // Every new payment is asked about: the same payee can be paid for different things.
            Dedupe.Decision.New -> {
              ask = true
              dao.insertExpense(base.copy(promptAt = now + Store.promptDelaySeconds(ctx) * 1000L))
            }
          }
        }
        is ParseResult.Received -> result = AlertResult.RECEIVED
        ParseResult.NeedsReview -> result = AlertResult.NEEDS_REVIEW
        ParseResult.Ignored -> result = AlertResult.IGNORED
      }
      val masked = Store.mask(if (title.isBlank()) text else "$title\n$text")
      dao.insertAlert(Alert(appPackage = pkg, text = masked, receivedAt = now, result = result, expenseId = expenseId))
      if (ask) Prompter.showDue(ctx)
    }
  }
}
