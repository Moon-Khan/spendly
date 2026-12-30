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
import com.spendly.reason.Prompter

/** Receives every posted notification; keeps only those from the bank and SMS apps the user picked in setup. */
class AlertListenerService : NotificationListenerService() {

  /** Shows any "kis liye?" prompt missed while Android had stopped the service. */
  override fun onListenerConnected() {
    Prompter.showDue(this)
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
    save(sbn.packageName, title, text, sbn.postTime)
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

  private fun save(pkg: String, title: String, text: String, postedAt: Long) {
    val ctx = applicationContext
    SpendlyDb.io.execute {
      val dao = SpendlyDb.get(ctx).dao()
      val now = System.currentTimeMillis()
      dao.deleteAlertsBefore(now - 30L * 24 * 60 * 60 * 1000)

      val masked = Store.mask(if (title.isBlank()) text else "$title\n$text")
      // shortcut: apps re-post the same alert when updating it; skip identical text within 2 minutes. Step 6 adds the full duplicate rules.
      if (dao.countSameAlert(pkg, masked, now - 2 * 60 * 1000) > 0) return@execute

      var result = AlertResult.IGNORED
      var expenseId: Long? = null
      when (val p = AlertParser.parse(text)) {
        is ParseResult.Payment -> {
          val existing = p.reference?.let { dao.expenseIdByReference(it) }
          if (existing != null) {
            result = AlertResult.SAME_REFERENCE
            expenseId = existing
          } else {
            result = AlertResult.SAVED
            expenseId = dao.insertExpense(
              Expense(
                amountPaisa = p.amountPaisa,
                mySharePaisa = p.amountPaisa,
                payee = p.payee,
                bank = p.bank,
                paidAt = p.paidAt ?: postedAt,
                reference = p.reference,
                promptAt = now + Store.promptDelaySeconds(ctx) * 1000L,
              ),
            )
          }
        }
        is ParseResult.Received -> result = AlertResult.RECEIVED
        ParseResult.NeedsReview -> result = AlertResult.NEEDS_REVIEW
        ParseResult.Ignored -> result = AlertResult.IGNORED
      }
      dao.insertAlert(Alert(appPackage = pkg, text = masked, receivedAt = now, result = result, expenseId = expenseId))
      if (result == AlertResult.SAVED) Prompter.showDue(ctx)
    }
  }
}
