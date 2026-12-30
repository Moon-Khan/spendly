package com.spendly.reason

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput

/** Receives a reason typed into the notification (inline reply). No screen opens. */
class ReasonReceiver : BroadcastReceiver() {
  override fun onReceive(ctx: Context, intent: Intent) {
    val id = intent.getLongExtra(Prompter.EXTRA_EXPENSE_ID, -1)
    val reason = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(Prompter.KEY_REASON)?.toString()
    if (id < 0 || reason.isNullOrBlank()) {
      if (id >= 0) Prompter.cancel(ctx, id)
      return
    }
    val pending = goAsync()
    Prompter.saveReason(ctx, id, reason) { category ->
      Prompter.showSaved(ctx, id, reason, category)
      pending.finish()
    }
  }
}
