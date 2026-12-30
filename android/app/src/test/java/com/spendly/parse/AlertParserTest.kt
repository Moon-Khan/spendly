package com.spendly.parse

import java.text.SimpleDateFormat
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

// Samples keep the bank's exact wording; names, account digits and IDs are made up.
class AlertParserTest {

  private fun at(s: String) = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.US).parse(s)!!.time

  @Test
  fun bahlRaastTransfer() {
    val text = "PKR 10.00 sent to ALI RAZA HBL/Konnect from your BAHL A/C 1234 on 30-12-2026 06:08 PM via Raast Tx ID BAHL000000001234"
    assertEquals(
      ParseResult.Payment(
        bank = "Bank AL Habib",
        amountPaisa = 1000,
        payee = "ALI RAZA HBL/Konnect",
        reference = "BAHL000000001234",
        paidAt = at("30-12-2026 06:08 PM"),
      ),
      AlertParser.parse(text),
    )
  }

  @Test
  fun bahlAmountWithCommasAndExtraSpaces() {
    val text = "PKR 2,500.50 sent to ALI TRADERS  from your BAHL A/C 1234 on 01-01-2027 11:59 AM via Raast\nTx ID BAHL000000005678"
    val p = AlertParser.parse(text) as ParseResult.Payment
    assertEquals(250050L, p.amountPaisa)
    assertEquals("ALI TRADERS", p.payee)
  }

  @Test
  fun bahlAppNotificationWithStarredAccount() {
    // As the app shows it: account written "*1234", 24-digit Tx ID.
    val text = "PKR 5.00 sent to ALI RAZA HBL/Konnect from your BAHL A/C *1234 on 30-12-2026 06:58 PM via Raast Tx ID BAHL000000000000000000001035"
    val p = AlertParser.parse(text) as ParseResult.Payment
    assertEquals(500L, p.amountPaisa)
    assertEquals("ALI RAZA HBL/Konnect", p.payee)
    assertEquals("BAHL000000000000000000001035", p.reference)
  }

  @Test
  fun bahlLoginAlertIsIgnored() {
    val text = "You have successfully logged in on vivo 1940 at 30-12-2026 06:57 PM. If not initiated by you, call (+92 21) 111 014 014."
    assertEquals(ParseResult.Ignored, AlertParser.parse(text))
  }

  @Test
  fun unknownMoneyTextNeedsReview() {
    assertEquals(ParseResult.NeedsReview, AlertParser.parse("PKR 500.00 received in your BAHL A/C 1234 from ALI"))
  }

  @Test
  fun otpIsIgnoredEvenWithAmount() {
    assertEquals(ParseResult.Ignored, AlertParser.parse("Your OTP for PKR 10.00 transfer is 123456"))
  }

  @Test
  fun chatterIsIgnored() {
    assertEquals(ParseResult.Ignored, AlertParser.parse("Ali: kal milte hain"))
  }

  @Test
  fun paisaIsExact() {
    assertEquals(1L, AlertParser.paisa("0.01"))
    assertEquals(123456789L, AlertParser.paisa("1,234,567.89"))
    assertEquals(50000L, AlertParser.paisa("500"))
  }
}
