package com.spendly.parse

/** JazzCash. Only a money-received sample so far; payments go to Needs review until one arrives. */
object JazzCashParser : BankParser {
  const val BANK = "JazzCash"

  // App notification, "Raast Incoming Payment":
  // "Rs 2 received from <Name> AC ****1234 in your JazzCash Mobile Account:****1234 via Raast. TID: <digits>"
  private val received = Regex("^Rs\\.? $AMOUNT received from (.+?) AC (\\S+) in your JazzCash Mobile Account: ?(\\S+) via (\\S+?)\\. TID: (\\S+)$")

  override fun parse(t: String): ParseResult? {
    val (amount, from, _, _, _, ref) = received.matchEntire(t)?.destructured ?: return null
    return ParseResult.Received(BANK, AlertParser.paisa(amount), from, ref)
  }
}
