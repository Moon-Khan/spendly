package com.spendly.rules

import com.spendly.db.Expense
import com.spendly.db.Status
import java.util.Calendar
import kotlin.math.abs

/** Avoiding double counting. Pure: the caller loads the expenses to compare against. */
object Dedupe {
  const val WINDOW_MS = 5 * 60 * 1000L

  sealed interface Decision {
    data object New : Decision
    /** Same reference number: the same payment. Keep one. */
    data class SameReference(val existingId: Long) : Decision
    /** Same amount and bank from another source (SMS vs app) within 5 minutes. Save as duplicate. */
    data class Duplicate(val existingId: Long) : Decision
    /** Two equal alerts from the same source. Could be two real payments: keep both, flag both. */
    data class FlagBoth(val existingId: Long) : Decision
  }

  fun check(
    amountPaisa: Long,
    bank: String,
    payee: String,
    reference: String?,
    paidAt: Long,
    sourcePackage: String,
    sameReferenceId: Long?,
    recent: List<Expense>,
  ): Decision {
    if (sameReferenceId != null) return Decision.SameReference(sameReferenceId)
    val alike = recent.filter {
      it.status != Status.DUPLICATE && it.amountPaisa == amountPaisa && it.bank == bank && abs(it.paidAt - paidAt) <= WINDOW_MS
    }
    alike.firstOrNull { it.sourcePackage != sourcePackage && (it.reference == null || reference == null) }
      ?.let { return Decision.Duplicate(it.id) }
    alike.firstOrNull { it.sourcePackage == sourcePackage && it.reference == null && reference == null && it.payee == payee }
      ?.let { return Decision.FlagBoth(it.id) }
    return Decision.New
  }
}

/** The evening reminder for payments still without a reason. */
object Reminder {
  const val HOUR = 23

  /** The next 11 pm after [now], in the phone's time zone. */
  fun nextAt(now: Long): Long {
    val c = Calendar.getInstance().apply {
      timeInMillis = now
      set(Calendar.HOUR_OF_DAY, HOUR)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_MONTH, 1)
    return c.timeInMillis
  }

  /** Title for the reminder, or null when everything is labelled (send none). */
  fun title(unlabelled: Int): String? = when (unlabelled) {
    0 -> null
    1 -> "1 payment still needs a reason"
    else -> "$unlabelled payments still need a reason"
  }
}
