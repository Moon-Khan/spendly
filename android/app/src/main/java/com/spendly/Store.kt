package com.spendly

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Setup choices. Expenses and alerts live in Room (SpendlyDb). */
object Store {
  private const val PREFS = "spendly"
  private const val KEY_SETTINGS = "settings"

  fun settings(ctx: Context): JSONObject =
    prefs(ctx).getString(KEY_SETTINGS, null)?.let { JSONObject(it) }
      ?: JSONObject().put("bankPackages", JSONArray()).put("nameSpellings", JSONArray()).put("ownAccounts", JSONArray())

  fun saveSettings(ctx: Context, json: JSONObject) {
    // The step 1 debug list lived here; Room holds alerts now.
    prefs(ctx).edit().putString(KEY_SETTINGS, json.toString()).remove("debug_alerts").apply()
  }

  fun chosenPackages(ctx: Context): Set<String> {
    val arr = settings(ctx).optJSONArray("bankPackages") ?: return emptySet()
    return (0 until arr.length()).map { arr.getString(it) }.toSet()
  }

  private const val KEY_NOTIFIERS = "notifiers"
  private var notifiers: MutableSet<String>? = null

  /**
   * Package names (never text) of apps that have shown a notification. Setup lists them, because
   * some SMS alerts come from a system part with no app icon (e.g. an "mms.service").
   */
  @Synchronized
  fun notifiers(ctx: Context): Set<String> =
    notifiers ?: prefs(ctx).getStringSet(KEY_NOTIFIERS, emptySet())!!.toMutableSet().also { notifiers = it }

  @Synchronized
  fun recordNotifier(ctx: Context, pkg: String) {
    val set = notifiers(ctx) as MutableSet<String>
    if (set.add(pkg)) prefs(ctx).edit().putStringSet(KEY_NOTIFIERS, HashSet(set)).apply()
  }

  /** Seconds between saving a payment and asking "kis liye?". */
  fun promptDelaySeconds(ctx: Context): Int = settings(ctx).optInt("promptDelaySeconds", 30)

  /** Speech recognition language: "ur-PK" (returns Urdu script) or "en-US". */
  fun speechLanguage(ctx: Context): String = settings(ctx).optString("speechLanguage", "ur-PK")

  /** Masks long digit runs (account / card / phone numbers), keeping the last 4. Amounts with commas stay readable. */
  fun mask(text: String): String =
    Regex("\\d{5,}").replace(text) { m -> "*".repeat(m.value.length - 4) + m.value.takeLast(4) }

  private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
