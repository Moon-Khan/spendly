package com.spendly.parse

import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Locale

/** What one alert means. Parsers are pure: text in, result out. */
sealed interface ParseResult {
  data class Payment(
    val bank: String,
    val amountPaisa: Long,
    val payee: String,
    val reference: String?,
    /** Time written in the alert, or null to use the notification time. */
    val paidAt: Long?,
    /** Cash taken out at an ATM: shown as "Cash withdrawn", not spending, never asked about. */
    val cash: Boolean = false,
  ) : ParseResult

  /** Money coming in. Never an expense; kept for matching repayments (step 7). */
  data class Received(
    val bank: String,
    val amountPaisa: Long,
    val from: String,
    val reference: String?,
  ) : ParseResult

  /** Not about money moving: OTP codes and the like. Logged, never an expense. */
  data object Ignored : ParseResult

  /** Mentions money but no parser can read it. Goes to Needs review; never guess an amount. */
  data object NeedsReview : ParseResult
}

/** One bank or wallet. Returns null when the text is not one of its known formats. */
interface BankParser {
  fun parse(t: String): ParseResult?
}

/** Payee shown for ATM withdrawals. */
internal const val CASH_WITHDRAWAL = "Cash withdrawal"

/** "2,500" or "2,500.50". */
internal const val AMOUNT = "([\\d,]+(?:\\.\\d{1,2})?)"

object AlertParser {
  private val parsers = listOf(BahlParser, HblParser, JazzCashParser, SadaPayParser)

  private val otp = Regex("\\b(OTP|one[- ]time (password|pin|code)|verification code)\\b", RegexOption.IGNORE_CASE)
  private val moneyWords = Regex(
    "\\b(PKR|Rs\\.?|rupees?|amount|debited|credited|sent|received|paid|payment|transfer(red)?|withdraw(n|al)?|purchase|bill)\\b",
    RegexOption.IGNORE_CASE,
  )

  fun parse(text: String): ParseResult {
    val t = text.replace(Regex("\\s+"), " ").trim()
    if (otp.containsMatchIn(t)) return ParseResult.Ignored
    for (p in parsers) p.parse(t)?.let { return it }
    return if (moneyWords.containsMatchIn(t)) ParseResult.NeedsReview else ParseResult.Ignored
  }

  /** "1,234.50" -> 123450 paisa, exactly. */
  internal fun paisa(amount: String): Long =
    BigDecimal(amount.replace(",", "")).movePointRight(2).longValueExact()

  internal fun time(text: String, pattern: String): Long? =
    try {
      SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(text)?.time
    } catch (e: java.text.ParseException) {
      null
    }
}
