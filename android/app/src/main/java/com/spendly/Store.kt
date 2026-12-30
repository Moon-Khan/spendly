package com.spendly

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Step 1 storage: setup choices and a capped debug list of received alerts.
 * shortcut: SharedPreferences + JSON, replace with Room (owned by Kotlin) in build step 2.
 */
object Store {
  private const val PREFS = "spendly"
  private const val KEY_SETTINGS = "settings"
  private const val KEY_ALERTS = "debug_alerts"
  private const val MAX_ALERTS = 100

  fun settings(ctx: Context): JSONObject =
    prefs(ctx).getString(KEY_SETTINGS, null)?.let { JSONObject(it) }
      ?: JSONObject().put("bankPackages", JSONArray()).put("nameSpellings", JSONArray()).put("ownAccounts", JSONArray())

  fun saveSettings(ctx: Context, json: JSONObject) {
    prefs(ctx).edit().putString(KEY_SETTINGS, json.toString()).apply()
  }

  fun chosenPackages(ctx: Context): Set<String> {
    val arr = settings(ctx).optJSONArray("bankPackages") ?: return emptySet()
    return (0 until arr.length()).map { arr.getString(it) }.toSet()
  }

  fun alerts(ctx: Context): JSONArray =
    prefs(ctx).getString(KEY_ALERTS, null)?.let { JSONArray(it) } ?: JSONArray()

  /** Adds an alert unless it repeats the newest one from the same notification (apps re-post on update). */
  @Synchronized
  fun addAlert(ctx: Context, alert: JSONObject) {
    val old = alerts(ctx)
    for (i in 0 until old.length()) {
      val a = old.getJSONObject(i)
      if (a.optString("key") == alert.optString("key")) {
        if (a.optString("text") == alert.optString("text")) return
        break
      }
    }
    val out = JSONArray().put(alert)
    for (i in 0 until minOf(old.length(), MAX_ALERTS - 1)) out.put(old.get(i))
    prefs(ctx).edit().putString(KEY_ALERTS, out.toString()).apply()
  }

  fun clearAlerts(ctx: Context) {
    prefs(ctx).edit().remove(KEY_ALERTS).apply()
  }

  /** Masks long digit runs (account / card / phone numbers), keeping the last 4. Amounts with commas stay readable. */
  fun mask(text: String): String =
    Regex("\\d{5,}").replace(text) { m -> "*".repeat(m.value.length - 4) + m.value.takeLast(4) }

  private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
