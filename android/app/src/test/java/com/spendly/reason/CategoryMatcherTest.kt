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

  private fun learned(reason: String, chosen: String): List<CategoryDef> {
    val id = cats.first { it.name == chosen }.id
    val changed = CategoryMatcher.learn(reason, id, cats).associateBy { it.id }
    return cats.map { changed[it.id] ?: it }
  }

  @Test
  fun learnsANewReason() {
    val after = learned("school ki fees", "Family")
    assertEquals("Family", CategoryMatcher.match("school fees", after).name)
    assertEquals("Family", CategoryMatcher.match("fees", after).name)
    assertEquals(false, "ki" in after.first { it.name == "Family" }.keywords) // filler not learned
  }

  @Test
  fun correctionMovesAWordBetweenCategories() {
    val after = learned("ammi ki dawai", "Family")
    assertEquals("Family", CategoryMatcher.match("ammi ki dawai", after).name)
    assertEquals(false, "dawai" in after.first { it.name == "Health" }.keywords)
  }

  @Test
  fun agreeingWithTheMatchLearnsNothing() =
    assertEquals(emptyList<CategoryDef>(), CategoryMatcher.learn("ghar ka rashan", 1, cats))
}
