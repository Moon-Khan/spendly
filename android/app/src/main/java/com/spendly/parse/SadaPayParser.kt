package com.spendly.parse

/** SadaPay. Only a money-received sample so far; payments go to Needs review until one arrives. */
object SadaPayParser : BankParser {
  const val BANK = "SadaPay"

  // App notification, "Money Received": "<Name> sent you PKR 4 🎉"
  private val received = Regex("^(.+?) sent you PKR $AMOUNT(?:\\s.*)?$")

  override fun parse(t: String): ParseResult? {
    val (from, amount) = received.matchEntire(t)?.destructured ?: return null
    return ParseResult.Received(BANK, AlertParser.paisa(amount), from, null)
  }
}
