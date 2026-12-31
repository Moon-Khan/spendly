package com.spendly.summary

import com.spendly.db.Expense
import com.spendly.db.Status

data class Line(val name: String, val paisa: Long, val count: Int)

data class Summary(
  /** Your own spending: your share of every counted expense. */
  val totalPaisa: Long,
  val count: Int,
  /** Counted expenses that still have no reason. */
  val unlabelled: Int,
  val byCategory: List<Line>,
  val byPayee: List<Line>,
  val byBank: List<Line>,
  /** ATM withdrawals: shown apart, not spending. */
  val cashPaisa: Long = 0,
)

object MonthSummary {
  const val NO_REASON = "No reason"

  /**
   * Own transfers and duplicates stay visible in the list but are not spending. Flagged
   * (needs review) payments are probably real, so they count until the user decides.
   */
  private val counted = setOf(Status.NEEDS_REASON, Status.COMPLETE, Status.NEEDS_REVIEW)

  fun summarize(expenses: List<Expense>, categoryNames: Map<Long, String>): Summary {
    val spent = expenses.filter { it.status in counted }
    fun lines(key: (Expense) -> String) = spent.groupBy(key)
      .map { (name, list) -> Line(name, list.sumOf { it.mySharePaisa }, list.size) }
      .sortedByDescending { it.paisa }
    return Summary(
      totalPaisa = spent.sumOf { it.mySharePaisa },
      count = spent.size,
      unlabelled = spent.count { it.status == Status.NEEDS_REASON },
      byCategory = lines { e -> e.categoryId?.let { categoryNames[it] } ?: NO_REASON },
      byPayee = lines { it.payee },
      byBank = lines { it.bank },
      cashPaisa = expenses.filter { it.status == Status.CASH }.sumOf { it.amountPaisa },
    )
  }
}
