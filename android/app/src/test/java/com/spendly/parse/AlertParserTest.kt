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
  fun bahlReceivedSmsIsNotAnExpense() {
    val text = "PKR 5.00 received from ALI RAZA HBL in your BAHL A/C **1234 on 30/12/2026 23:17:41 via RAAST Tx ID MBMB00000000000000001"
    assertEquals(
      ParseResult.Received("Bank AL Habib", 500, "ALI RAZA HBL", "MBMB00000000000000001"),
      AlertParser.parse(text),
    )
  }

  // HBL Mobile app notifications, "Transaction Alert: Raast Transfer". Three receiving banks.
  @Test
  fun hblRaastToAnotherBank() {
    val text = "PKR 5 sent to ALI RAZA Bank AL Habib Limited from your HBL A/C *1234 on 30-Dec-2026 23:17 via RAAST Tx ID 0000000001 UAN: 000111111425"
    assertEquals(
      ParseResult.Payment(
        bank = "HBL",
        amountPaisa = 500,
        payee = "ALI RAZA Bank AL Habib Limited",
        reference = "0000000001",
        paidAt = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.US).parse("30-12-2026 23:17")!!.time,
      ),
      AlertParser.parse(text),
    )
  }

  @Test
  fun hblRaastToJazzCashPayeeWithSlashAndSpace() {
    val text = "PKR 2 sent to ALI RAZA Mobilink Microfinance Bank Ltd/ Jazzcash from your HBL A/C *1234 on 30-Dec-2026 23:27 via RAAST Tx ID 0000000002 UAN: 000111111425"
    val p = AlertParser.parse(text) as ParseResult.Payment
    assertEquals(200L, p.amountPaisa)
    assertEquals("ALI RAZA Mobilink Microfinance Bank Ltd/ Jazzcash", p.payee)
    assertEquals("0000000002", p.reference)
  }

  @Test
  fun hblRaastToSadaPay() {
    val text = "PKR 4 sent to ALI RAZA SadaPay from your HBL A/C *1234 on 30-Dec-2026 23:34 via RAAST Tx ID 0000000003 UAN: 000111111425"
    val p = AlertParser.parse(text) as ParseResult.Payment
    assertEquals(400L, p.amountPaisa)
    assertEquals("ALI RAZA SadaPay", p.payee)
  }

  @Test
  fun jazzCashReceivedIsNotAnExpense() {
    val text = "Rs 2 received from Ali Raza AC ***************000001234 in your JazzCash Mobile Account:03000000000 via Raast. TID: 000000000001"
    assertEquals(ParseResult.Received("JazzCash", 200, "Ali Raza", "000000000001"), AlertParser.parse(text))
  }

  @Test
  fun sadaPayReceivedWithEmojiIsNotAnExpense() {
    assertEquals(ParseResult.Received("SadaPay", 400, "Ali Raza", null), AlertParser.parse("Ali Raza sent you PKR 4 🎉"))
  }

  @Test
  fun unknownMoneyTextNeedsReview() {
    assertEquals(ParseResult.NeedsReview, AlertParser.parse("PKR 500.00 credited to your BAHL A/C 1234 by ALI"))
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

  private fun secs(s: String, pattern: String) = SimpleDateFormat(pattern, Locale.US).parse(s)!!.time

  @Test
  fun hblDebitCard() {
    val text = "Your HBL Debit Card has been charged for a Transaction of PKR 997.00 on 31/12/2026 16:10:19."
    assertEquals(
      ParseResult.Payment("HBL", 99700, "HBL Debit Card", null, secs("31/12/2026 16:10:19", "dd/MM/yyyy HH:mm:ss")),
      AlertParser.parse(text),
    )
  }

  @Test
  fun hblAtmIsCash() {
    val text = "Your HBL A/C 1234***45678 has been debited with PKR 3,000.00 on 27/12/2026 21:49:35 for ATM Cash Withdrawal."
    assertEquals(
      ParseResult.Payment("HBL", 300000, "Cash withdrawal", null, secs("27/12/2026 21:49:35", "dd/MM/yyyy HH:mm:ss"), cash = true),
      AlertParser.parse(text),
    )
  }

  @Test
  fun hblDebitForSomethingUnknownGoesToReview() {
    val text = "Your HBL A/C 1234***45678 has been debited with PKR 3,000.00 on 27/12/2026 21:49:35 for Bill Payment."
    assertEquals(ParseResult.NeedsReview, AlertParser.parse(text))
  }

  @Test
  fun bahlPosCard() {
    val text = "You made a POS transaction of PKR 3,958.00 at ALI STORE from BAHL A/C **1234 through your Visa Silver Debit Card on 13-12-2026 21:33:35"
    assertEquals(
      ParseResult.Payment("Bank AL Habib", 395800, "ALI STORE", null, secs("13-12-2026 21:33:35", "dd-MM-yyyy HH:mm:ss")),
      AlertParser.parse(text),
    )
  }

  @Test
  fun bahlAtmIsCash() {
    val text = "Dear Customer, you have made a Cash Withdrawal of PKR 2,000.00 at BAHL ATM from A/C **1234. For assistance, call (+9221) 111-014-014"
    assertEquals(
      ParseResult.Payment("Bank AL Habib", 200000, "Cash withdrawal", null, null, cash = true),
      AlertParser.parse(text),
    )
  }

  @Test
  fun jazzCashRaastSent() {
    val text = "Dear ALI RAZA, an amount of Rs. 167 has been successfully sent to ALI RAZA of IBAN No: **1234 on 2026-12-31 at 23:37:31. TID:000000000009 via RAAST"
    assertEquals(
      ParseResult.Payment("JazzCash", 16700, "ALI RAZA", "000000000009", secs("2026-12-31 23:37:31", "yyyy-MM-dd HH:mm:ss")),
      AlertParser.parse(text),
    )
  }
}
