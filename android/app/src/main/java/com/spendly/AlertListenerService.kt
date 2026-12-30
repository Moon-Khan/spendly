package com.spendly

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONObject

/** Receives every posted notification; keeps only those from the bank and SMS apps the user picked in setup. */
class AlertListenerService : NotificationListenerService() {

  override fun onNotificationPosted(sbn: StatusBarNotification) {
    if (sbn.packageName !in Store.chosenPackages(this)) return
    val n = sbn.notification
    // Group summaries only repeat their children ("3 new messages").
    if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
    val e = n.extras
    val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
    val big = e.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
    val lines = e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n")
    val text = big ?: lines ?: e.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
    if (title.isBlank() && text.isBlank()) return

    Store.addAlert(
      this,
      JSONObject()
        .put("key", sbn.key)
        .put("packageName", sbn.packageName)
        .put("title", Store.mask(title))
        .put("text", Store.mask(text))
        .put("postedAt", sbn.postTime)
        .put("receivedAt", System.currentTimeMillis()),
    )
  }
}
