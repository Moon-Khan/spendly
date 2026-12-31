package com.spendly.reason

import com.spendly.db.SpendlyDao
import com.spendly.db.Status

/** Saving a reason, from any input: prompt, voice box or the Expenses screen. Call on the db thread. */
object Labels {
  /** Picks the category from the reason and saves both. Returns the category name. */
  fun label(dao: SpendlyDao, expenseId: Long, reason: String): String {
    val text = reason.trim()
    val cat = CategoryMatcher.match(text, dao.categories().map { it.toDef() })
    dao.setLabel(expenseId, text, cat.id, Status.COMPLETE)
    return cat.name
  }
}
