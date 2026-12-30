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
  ) : ParseResult

  /** Not about money moving: OTP codes and the like. Logged, never an expense. */
  data object Ignored : ParseResult

  /** Mentions money but no parser can read it. Goes to Needs review; never guess an amount. */
  data object NeedsReview : ParseResult
}

object AlertParser {
  private val parsers = listOf(BahlParser)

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

/** Bank AL Habib. Formats come only from real samples; add each new one with its test. */
object BahlParser {
  const val BANK = "Bank AL Habib"

  // Sample (app notification, com.alhabib.digitalapp):
  // "PKR 10.00 sent to <NAME> HBL/Konnect from your BAHL A/C <4 digits> on 30-12-2026 06:08 PM via Raast Tx ID BAHL<digits>"
  private val sent = Regex(
    "^PKR ([\\d,]+(?:\\.\\d{1,2})?) sent to (.+?) from your BAHL A/C (\\S+) on " +
      "(\\d{2}-\\d{2}-\\d{4} \\d{2}:\\d{2} [AP]M) via (.+?) Tx ID (\\S+)$",
  )

  fun parse(t: String): ParseResult? {
    val m = sent.matchEntire(t) ?: return null
    val (amount, payee, _, at, _, ref) = m.destructured
    return ParseResult.Payment(
      bank = BANK,
      amountPaisa = AlertParser.paisa(amount),
      payee = payee,
      reference = ref,
      paidAt = AlertParser.time(at, "dd-MM-yyyy hh:mm a"),
    )
  }
}
