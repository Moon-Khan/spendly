package com.spendly.parse

/** JazzCash. Formats come only from real samples; add each new one with its test. */
object JazzCashParser : BankParser {
  const val BANK = "JazzCash"

  // App notification, "Raast Incoming Payment":
  // "Rs 2 received from <Name> AC ****1234 in your JazzCash Mobile Account:****1234 via Raast. TID: <digits>"
  private val received = Regex("^Rs\\.? $AMOUNT received from (.+?) AC (\\S+) in your JazzCash Mobile Account: ?(\\S+) via (\\S+?)\\. TID: (\\S+)$")

  // Raast transfer out:
  // "Dear <NAME>, an amount of Rs. 167 has been successfully sent to <NAME> of IBAN No: **1234 on 2026-12-31 at 23:37:31. TID:<digits> via RAAST"
  private val sent = Regex(
    "^Dear .+?, an amount of Rs\\.? $AMOUNT has been successfully sent to (.+?) of IBAN No: (\\S+) on " +
      "(\\d{4}-\\d{2}-\\d{2}) at (\\d{2}:\\d{2}:\\d{2})\\. TID: ?(\\S+) via (\\S+)$",
  )

  override fun parse(t: String): ParseResult? {
    sent.matchEntire(t)?.destructured?.let { (amount, payee, _, day, time, ref, _) ->
      return ParseResult.Payment(BANK, AlertParser.paisa(amount), payee, ref, AlertParser.time("$day $time", "yyyy-MM-dd HH:mm:ss"))
    }
    val (amount, from, _, _, _, ref) = received.matchEntire(t)?.destructured ?: return null
    return ParseResult.Received(BANK, AlertParser.paisa(amount), from, ref)
  }
}
