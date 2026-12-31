package com.spendly.parse

/** HBL. Formats come only from real samples; add each new one with its test. */
object HblParser : BankParser {
  const val BANK = "HBL"

  // App notification (HBL Mobile), "Transaction Alert: Raast Transfer":
  // "PKR 5 sent to <NAME> Bank AL Habib Limited from your HBL A/C *1234 on 30-Dec-2026 23:17 via RAAST Tx ID <digits> UAN: <digits>"
  private val sent = Regex(
    "^PKR $AMOUNT sent to (.+?) from your HBL A/C (\\S+) on " +
      "(\\d{2}-[A-Za-z]{3}-\\d{4} \\d{2}:\\d{2}) via (\\S+) Tx ID (\\S+)(?: UAN: \\S+)?$",
  )

  override fun parse(t: String): ParseResult? {
    val (amount, payee, _, at, _, ref) = sent.matchEntire(t)?.destructured ?: return null
    return ParseResult.Payment(BANK, AlertParser.paisa(amount), payee, ref, AlertParser.time(at, "dd-MMM-yyyy HH:mm"))
  }
}
