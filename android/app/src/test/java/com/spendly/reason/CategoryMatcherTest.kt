package com.spendly.reason

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryMatcherTest {
  private val cats = CategoryMatcher.STARTING.mapIndexed { i, (name, kw) -> CategoryDef(i + 1L, name, kw) }

  private fun cat(reason: String) = CategoryMatcher.match(reason, cats).name

  @Test fun romanUrduRashan() = assertEquals("Groceries", cat("ghar ka rashan"))

  @Test fun urduScriptRashan() = assertEquals("Groceries", cat("گھر کا راشن"))

  @Test fun capitalsAndPunctuation() = assertEquals("Groceries", cat("Ghar ka RASHAN!"))

  @Test fun english() = assertEquals("Petrol and Transport", cat("petrol for the car"))

  @Test fun multiWordKeyword() = assertEquals("Family", cat("ghar walon ke liye"))

  @Test fun earlierCategoryWins() = assertEquals("Health", cat("ammi ki dawai"))

  @Test fun wholeWordsOnly() = assertEquals("Other", cat("billi ka khilona")) // "billi" is not "bill"

  @Test fun doubledVowels() = assertEquals("Groceries", cat("ghar ka raashan"))

  @Test fun missingLetter() = assertEquals("Groceries", cat("ghar ka rashn"))

  @Test fun pluralSuffix() = assertEquals("Groceries", cat("sabziyan li"))

  @Test fun englishTypo() = assertEquals("Health", cat("medicin li"))

  @Test fun namesDoNotMatchLoosely() = assertEquals("Other", cat("Ali Khan ko diye")) // "khan" is not "khana"

  @Test fun exactBeatsClose() = assertEquals("Food", cat("raashan nahi, pizza")) // exact "pizza" beats close "raashan"

  @Test fun noMatchIsOther() = assertEquals("Other", cat("kuch bhi"))

  @Test
  fun snacksAreFood() {
    assertEquals("Food", cat("biscuits liye"))
    assertEquals("Food", cat("for biscuit"))
  }
}
