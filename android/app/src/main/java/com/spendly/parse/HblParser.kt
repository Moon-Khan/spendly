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

  // SMS, debit card (the shop is not named):
  // "Your HBL Debit Card has been charged for a Transaction of PKR 997.00 on 31/12/2026 16:10:19."
  private val card = Regex(
    "^Your HBL Debit Card has been charged for a Transaction of PKR $AMOUNT on " +
      "(\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2})\\.?$",
  )

  // SMS, ATM. Only "ATM Cash Withdrawal" is known; other "for ..." purposes go to review.
  // "Your HBL A/C 1234***5678 has been debited with PKR 3,000.00 on 27/12/2026 21:49:35 for ATM Cash Withdrawal."
  private val atm = Regex(
    "^Your HBL A/C (\\S+) has been debited with PKR $AMOUNT on " +
      "(\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}) for ATM Cash Withdrawal\\.?$",
  )

  private const val SLASH_TIME = "dd/MM/yyyy HH:mm:ss"

  override fun parse(t: String): ParseResult? {
    sent.matchEntire(t)?.destructured?.let { (amount, payee, _, at, _, ref) ->
      return ParseResult.Payment(BANK, AlertParser.paisa(amount), payee, ref, AlertParser.time(at, "dd-MMM-yyyy HH:mm"))
    }
    card.matchEntire(t)?.destructured?.let { (amount, at) ->
      return ParseResult.Payment(BANK, AlertParser.paisa(amount), "HBL Debit Card", null, AlertParser.time(at, SLASH_TIME))
    }
    atm.matchEntire(t)?.destructured?.let { (_, amount, at) ->
      return ParseResult.Payment(BANK, AlertParser.paisa(amount), CASH_WITHDRAWAL, null, AlertParser.time(at, SLASH_TIME), cash = true)
    }
    return null
  }
}
