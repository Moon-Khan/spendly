package com.spendly.reason

/** A category and its keywords (Roman Urdu, English and Urdu script). */
data class CategoryDef(val id: Long, val name: String, val keywords: List<String>)

object CategoryMatcher {
  const val OTHER = "Other"

  /**
   * Starting categories, in priority order: when a reason matches two, the earlier wins
   * ("ammi ki dawai" is Health, not Family). Urdu script is needed because Urdu speech
   * recognition returns it. Misheard words get added here as they turn up.
   */
  val STARTING: List<Pair<String, List<String>>> = listOf(
    "Groceries" to listOf(
      "rashan", "ration", "grocery", "groceries", "sabzi", "sabzian", "doodh", "milk", "atta", "aata", "cheeni",
      "sugar", "daal", "dal", "anday", "anda", "eggs", "fruit", "phal", "kiryana", "karyana",
      "راشن", "سبزی", "دودھ", "آٹا", "چینی", "دال", "انڈے", "پھل", "کریانہ",
    ),
    "Food" to listOf(
      "khana", "food", "lunch", "dinner", "breakfast", "nashta", "pizza", "burger", "biryani", "chai", "tea",
      "restaurant", "dhaba", "shawarma", "kfc",
      "کھانا", "ناشتہ", "چائے", "پیزا", "برگر", "بریانی",
    ),
    "Petrol and Transport" to listOf(
      "petrol", "fuel", "diesel", "cng", "uber", "careem", "indrive", "bykea", "rickshaw", "taxi", "bus", "fare",
      "parking", "toll", "metro",
      "پیٹرول", "پٹرول", "ڈیزل", "رکشہ", "ٹیکسی", "بس",
    ),
    "Bills" to listOf(
      "bill", "bills", "bijli", "electricity", "gas", "pani", "water", "internet", "wifi", "load", "recharge",
      "topup", "top up", "package",
      "بل", "بجلی", "گیس", "پانی", "انٹرنیٹ", "لوڈ",
    ),
    "Rent" to listOf("rent", "kiraya", "کرایہ"),
    "Shopping" to listOf(
      "shopping", "kapray", "kapde", "kapre", "clothes", "shoes", "joote", "jootay", "jutay",
      "شاپنگ", "کپڑے", "جوتے",
    ),
    "Health" to listOf(
      "dawai", "dawa", "medicine", "doctor", "hospital", "clinic", "pharmacy", "lab",
      "دوائی", "دوا", "ڈاکٹر", "ہسپتال",
    ),
    "Family" to listOf(
      "ammi", "ami", "abbu", "abu", "family", "bhai", "behen", "bahen", "wife", "biwi", "bachay", "bachon",
      "ghar walon", "ghar walo",
      "امی", "ابو", "بھائی", "بہن", "گھر والوں",
    ),
    "Friends" to listOf("dost", "friend", "friends", "yaar", "دوست"),
    OTHER to emptyList(),
  )

  private val split = Regex("[^\\p{L}\\p{N}]+")

  /**
   * Category for a spoken or typed reason. Exact keywords win; if none match, close spellings do
   * (raashan, rashn, sabziyan, medicin). No match: Other.
   */
  fun match(reason: String, categories: List<CategoryDef>): CategoryDef {
    val words = reason.lowercase().split(split).filter { it.isNotEmpty() }
    val padded = " " + words.joinToString(" ") + " "
    return categories.firstOrNull { c -> c.keywords.any { k -> " ${k.lowercase()} " in padded } }
      ?: categories.firstOrNull { c -> c.keywords.any { k -> words.any { w -> close(w, k.lowercase()) } } }
      ?: categories.first { it.name == OTHER }
  }

  /** Filler words that say nothing about the category. */
  private val stopWords = setOf(
    "ka", "ki", "ke", "ko", "se", "ne", "liye", "lie", "liya", "wala", "wali", "wale", "aur", "bhi", "hai", "tha",
    "thi", "diye", "diya", "dia", "do", "de", "kar", "mera", "meri", "mere", "apna", "apni", "apne", "ye", "wo",
    "for", "the", "and", "of", "to", "a", "an", "in", "on", "my", "with", "from", "is", "was",
    "کا", "کی", "کے", "کو", "سے", "نے", "لیے", "لئے", "اور", "بھی", "ہے", "میرا", "میری", "میرے",
  )

  /**
   * Learns from a correction: when the user puts a reason in a different category than the
   * matcher chose, that reason's words become keywords of the chosen category and stop being
   * keywords elsewhere, so the same reason lands there next time. Returns only changed categories.
   */
  fun learn(reason: String, chosenId: Long, categories: List<CategoryDef>): List<CategoryDef> {
    if (match(reason, categories).id == chosenId) return emptyList()
    val words = reason.lowercase().split(split)
      .filter { it.length >= 3 && it !in stopWords && it.none(Char::isDigit) }
      .toSet()
    if (words.isEmpty()) return emptyList()
    return categories.mapNotNull { c ->
      val kept = c.keywords.filter { it.lowercase() !in words }
      val updated = if (c.id == chosenId) kept + words.filter { w -> kept.none { it.lowercase() == w } } else kept
      if (updated == c.keywords) null else c.copy(keywords = updated)
    }
  }

  /**
   * Same word with a small spelling slip. Both words need 5+ letters after collapsing doubled
   * letters, so short words and names ("bill"/"billi", "khan"/"khana") never match loosely.
   */
  internal fun close(word: String, keyword: String): Boolean {
    if (' ' in keyword) return false
    val w = collapse(word)
    val k = collapse(keyword)
    if (w.length < 5 || k.length < 5) return false
    return w.startsWith(k) || editDistance(w, k) <= 1
  }

  /** "raashan" -> "rashan", "chaai" -> "chai". Roman Urdu spells long vowels by doubling. */
  private fun collapse(s: String) = s.replace(Regex("(.)\\1+"), "$1")

  /** Levenshtein distance, stopping early once it passes 1. */
  private fun editDistance(a: String, b: String): Int {
    if (kotlin.math.abs(a.length - b.length) > 1) return 2
    var prev = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
      val cur = IntArray(b.length + 1)
      cur[0] = i
      for (j in 1..b.length) {
        cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
      }
      prev = cur
    }
    return prev[b.length]
  }
}
