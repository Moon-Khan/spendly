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

  /** Category for a spoken or typed reason. No keyword match: Other. */
  fun match(reason: String, categories: List<CategoryDef>): CategoryDef {
    val words = reason.lowercase().split(split).filter { it.isNotEmpty() }
    val padded = " " + words.joinToString(" ") + " "
    return categories.firstOrNull { c -> c.keywords.any { k -> " ${k.lowercase()} " in padded } }
      ?: categories.first { it.name == OTHER }
  }
}
