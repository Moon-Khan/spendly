package com.spendly.rules

import com.spendly.db.Expense
import com.spendly.db.Status
import com.spendly.rules.Dedupe.Decision
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RulesTest {
  private val t0 = 1_000_000_000_000L
  private val min = 60_000L
  private val app = "bank.app"
  private val sms = "sms.service"

  private fun e(id: Long, ref: String?, src: String, at: Long = t0, paisa: Long = 250000, payee: String = "ALI TRADERS", status: String = Status.NEEDS_REASON) =
    Expense(id = id, amountPaisa = paisa, mySharePaisa = paisa, payee = payee, bank = "HBL", paidAt = at, reference = ref, status = status, sourcePackage = src)

  private fun check(ref: String?, src: String, recent: List<Expense>, sameRef: Long? = null, at: Long = t0, payee: String = "ALI TRADERS") =
    Dedupe.check(250000, "HBL", payee, ref, at, src, sameRef, recent)

  // Avoiding double counting

  @Test fun sameReferenceKeepsOne() = assertEquals(Decision.SameReference(7), check("R1", app, emptyList(), sameRef = 7))

  @Test fun smsAndAppWithin5MinutesIsDuplicate() =
    assertEquals(Decision.Duplicate(1), check(null, sms, listOf(e(1, "R1", app)), at = t0 + 4 * min))

  @Test fun smsAndAppAfter5MinutesAreSeparate() =
    assertEquals(Decision.New, check(null, sms, listOf(e(1, "R1", app)), at = t0 + 6 * min))

  @Test fun bothSourcesWithDifferentReferencesAreSeparate() =
    assertEquals(Decision.New, check("R2", sms, listOf(e(1, "R1", app))))

  @Test fun differentAmountIsNotADuplicate() =
    assertEquals(Decision.New, check(null, sms, listOf(e(1, null, app, paisa = 100))))

  @Test fun twoEqualAlertsFromOneSourceAreFlagged() =
    assertEquals(Decision.FlagBoth(1), check(null, app, listOf(e(1, null, app))))

  @Test fun equalAmountToAnotherPayeeFromOneSourceIsNew() =
    assertEquals(Decision.New, check(null, app, listOf(e(1, null, app)), payee = "SHOP"))

  @Test fun alreadyMarkedDuplicateIsIgnored() =
    assertEquals(Decision.New, check(null, sms, listOf(e(1, null, app, status = Status.DUPLICATE))))

  // 11 pm reminder

  private fun at(h: Int, m: Int) = Calendar.getInstance().apply {
    set(2026, Calendar.DECEMBER, 31, h, m, 0)
    set(Calendar.MILLISECOND, 0)
  }.timeInMillis

  @Test fun reminderLaterToday() = assertEquals(at(23, 0), Reminder.nextAt(at(14, 10)))

  @Test fun reminderTomorrowAfter11pm() = assertEquals(at(23, 0) + 24 * 60 * min, Reminder.nextAt(at(23, 30)))

  @Test fun noReminderWhenAllLabelled() = assertNull(Reminder.title(0))

  @Test fun reminderCountsUnlabelled() = assertEquals("3 payments still need a reason", Reminder.title(3))
}
