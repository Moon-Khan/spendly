package com.spendly.parse

/** Bank AL Habib. Formats come only from real samples; add each new one with its test. */
object BahlParser : BankParser {
  const val BANK = "Bank AL Habib"

  // App notification (AL Habib Digital), "RAAST Fund Transfer":
  // "PKR 10.00 sent to <NAME> HBL/Konnect from your BAHL A/C *1234 on 30-12-2026 06:08 PM via Raast Tx ID BAHL<digits>"
  private val sent = Regex(
    "^PKR $AMOUNT sent to (.+?) from your BAHL A/C (\\S+) on " +
      "(\\d{2}-\\d{2}-\\d{4} \\d{2}:\\d{2} [AP]M) via (.+?) Tx ID (\\S+)$",
  )

  // SMS from 9224:
  // "PKR 5.00 received from <Name> HBL in your BAHL A/C **1234 on 30/12/2026 23:17:41 via RAAST Tx ID <id>"
  private val received = Regex(
    "^PKR $AMOUNT received from (.+?) in your BAHL A/C (\\S+) on " +
      "(\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}) via (\\S+) Tx ID (\\S+)$",
  )

  override fun parse(t: String): ParseResult? {
    sent.matchEntire(t)?.destructured?.let { (amount, payee, _, at, _, ref) ->
      return ParseResult.Payment(BANK, AlertParser.paisa(amount), payee, ref, AlertParser.time(at, "dd-MM-yyyy hh:mm a"))
    }
    received.matchEntire(t)?.destructured?.let { (amount, from, _, _, _, ref) ->
      return ParseResult.Received(BANK, AlertParser.paisa(amount), from, ref)
    }
    return null
  }
}
