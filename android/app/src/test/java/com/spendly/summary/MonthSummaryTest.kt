package com.spendly.summary

import com.spendly.db.Expense
import com.spendly.db.Status
import org.junit.Assert.assertEquals
import org.junit.Test

class MonthSummaryTest {
  private fun e(paisa: Long, payee: String, cat: Long?, status: String, bank: String = "Bank AL Habib", share: Long = paisa) =
    Expense(amountPaisa = paisa, mySharePaisa = share, payee = payee, bank = bank, paidAt = 0, reference = null, categoryId = cat, status = status)

  private val names = mapOf(1L to "Groceries", 2L to "Food")

  @Test
  fun totalsMatchAHandCount() {
    val s = MonthSummary.summarize(
      listOf(
        e(250000, "Ali Traders", 1, Status.COMPLETE), // 2,500
        e(50000, "Ali Traders", 1, Status.COMPLETE), //    500
        e(600000, "Pizza Place", 2, Status.COMPLETE, share = 200000), // 6,000 paid, 2,000 mine
        e(10000, "Shop", null, Status.NEEDS_REASON, bank = "HBL"), //  100
        e(99900, "Me", null, Status.OWN_TRANSFER), // not spending
        e(250000, "Ali Traders", 1, Status.DUPLICATE), // not spending
      ),
      names,
    )
    assertEquals(510000L, s.totalPaisa) // 2,500 + 500 + 2,000 + 100
    assertEquals(4, s.count)
    assertEquals(1, s.unlabelled)
    assertEquals(
      listOf(Line("Groceries", 300000, 2), Line("Food", 200000, 1), Line(MonthSummary.NO_REASON, 10000, 1)),
      s.byCategory,
    )
    assertEquals(Line("Ali Traders", 300000, 2), s.byPayee.first())
    assertEquals(listOf(Line("Bank AL Habib", 500000, 3), Line("HBL", 10000, 1)), s.byBank)
  }

  @Test
  fun cashWithdrawnIsShownApartNotSpending() {
    val s = MonthSummary.summarize(listOf(e(200000, "Cash withdrawal", null, Status.CASH), e(10000, "Shop", 1, Status.COMPLETE)), names)
    assertEquals(10000L, s.totalPaisa)
    assertEquals(1, s.count)
    assertEquals(0, s.unlabelled)
    assertEquals(200000L, s.cashPaisa)
  }

  @Test
  fun flaggedPaymentsCountUntilResolved() {
    val s = MonthSummary.summarize(listOf(e(10000, "Shop", 1, Status.NEEDS_REVIEW), e(10000, "Shop", 1, Status.NEEDS_REVIEW)), names)
    assertEquals(20000L, s.totalPaisa)
  }

  @Test
  fun emptyMonth() {
    val s = MonthSummary.summarize(emptyList(), names)
    assertEquals(0L, s.totalPaisa)
    assertEquals(emptyList<Line>(), s.byCategory)
  }
}
