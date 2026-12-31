package com.spendly

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.facebook.react.ReactPackage
import com.facebook.react.bridge.NativeModule
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import com.facebook.react.uimanager.ViewManager
import com.spendly.db.AlertResult
import com.spendly.db.Expense
import com.spendly.db.SpendlyDao
import com.spendly.db.SpendlyDb
import com.spendly.db.Status
import com.spendly.parse.AlertParser
import com.spendly.parse.ParseResult
import com.spendly.reason.Labels
import com.spendly.summary.Line
import com.spendly.summary.MonthSummary
import java.util.Calendar
import org.json.JSONArray
import org.json.JSONObject

/** Bridge: React Native reads and writes everything through here, as JSON strings. */
class SpendlyModule(private val ctx: ReactApplicationContext) : ReactContextBaseJavaModule(ctx) {
  override fun getName() = "Spendly"

  @ReactMethod
  fun getInstalledApps(promise: Promise) {
    val pm = ctx.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val launchable = pm.queryIntentActivities(launcher, PackageManager.MATCH_ALL)
      .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
    // Plus apps without an icon that have posted notifications, such as the phone's SMS service.
    val notifiers = Store.notifiers(ctx).map { it to appLabel(it) }
    val apps = (launchable + notifiers)
      .filter { it.first != ctx.packageName }
      .distinctBy { it.first }
      .sortedBy { it.second.lowercase() }
    val arr = JSONArray()
    apps.forEach { (pkg, label) -> arr.put(JSONObject().put("packageName", pkg).put("label", label)) }
    promise.resolve(arr.toString())
  }

  @ReactMethod
  fun getSettings(promise: Promise) = promise.resolve(Store.settings(ctx).toString())

  @ReactMethod
  fun saveSettings(json: String, promise: Promise) {
    try {
      Store.saveSettings(ctx, JSONObject(json))
      promise.resolve(true)
    } catch (e: Exception) {
      promise.reject("bad_settings", e)
    }
  }

  @ReactMethod
  fun isListenerEnabled(promise: Promise) =
    promise.resolve(NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName))

  @ReactMethod
  fun openListenerSettings() {
    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
  }

  /** App info page, where Android 13+ hides "Allow restricted settings" in the menu. */
  @ReactMethod
  fun openAppInfo() {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
    ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
  }

  /** Alerts received in the last 30 days, each with the expense it saved (if any). */
  @ReactMethod
  fun getDebugAlerts(promise: Promise) = db(promise) { dao ->
    JSONArray().apply {
      dao.recentAlerts().forEach { a ->
        put(
          JSONObject()
            .put("id", a.id)
            .put("packageName", a.appPackage)
            .put("text", a.text)
            .put("receivedAt", a.receivedAt)
            .put("result", a.result)
            .put("amountPaisa", a.amountPaisa ?: JSONObject.NULL)
            .put("payee", a.payee ?: JSONObject.NULL)
            .put("bank", a.bank ?: JSONObject.NULL)
            .put("reason", a.reason ?: JSONObject.NULL)
            .put("category", a.category ?: JSONObject.NULL),
        )
      }
    }.toString()
  }

  @ReactMethod
  fun clearDebugAlerts(promise: Promise) = db(promise) { it.deleteAllAlerts(); true }

  /** One month (1-12, local time): the summary and its expenses. */
  @ReactMethod
  fun getMonth(year: Int, month: Int, promise: Promise) = db(promise) { dao ->
    val start = Calendar.getInstance().apply { clear(); set(year, month - 1, 1) }
    val end = (start.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
    val expenses = dao.expensesBetween(start.timeInMillis, end.timeInMillis)
    val names = dao.categories().associate { it.id to it.name }
    val sum = MonthSummary.summarize(expenses, names)
    fun lines(l: List<Line>) = JSONArray().apply {
      l.forEach { put(JSONObject().put("name", it.name).put("paisa", it.paisa).put("count", it.count)) }
    }
    JSONObject()
      .put("totalPaisa", sum.totalPaisa)
      .put("count", sum.count)
      .put("unlabelled", sum.unlabelled)
      .put("byCategory", lines(sum.byCategory))
      .put("byPayee", lines(sum.byPayee))
      .put("byBank", lines(sum.byBank))
      .put("cashPaisa", sum.cashPaisa)
      .put(
        "expenses",
        JSONArray().apply {
          expenses.forEach { e ->
            put(
              JSONObject()
                .put("id", e.id)
                .put("amountPaisa", e.amountPaisa)
                .put("mySharePaisa", e.mySharePaisa)
                .put("payee", e.payee)
                .put("bank", e.bank)
                .put("paidAt", e.paidAt)
                .put("reason", e.reason ?: JSONObject.NULL)
                .put("categoryId", e.categoryId ?: JSONObject.NULL)
                .put("category", e.categoryId?.let { names[it] } ?: JSONObject.NULL)
                .put("status", e.status),
            )
          }
        },
      )
      .toString()
  }

  /** Sets an expense's reason from the app. Its category always comes from the reason (no match: Other). */
  /** categoryId > 0 is the user's pick; otherwise the category comes from the reason's words. */
  @ReactMethod
  fun labelExpense(id: Double, reason: String, categoryId: Double, promise: Promise) = db(promise) { dao ->
    val text = reason.trim()
    when {
      categoryId > 0 -> dao.setLabel(id.toLong(), text.ifEmpty { null }, categoryId.toLong(), Status.COMPLETE)
      text.isEmpty() -> dao.setLabel(id.toLong(), null, null, Status.NEEDS_REASON)
      else -> Labels.label(dao, id.toLong(), text)
    }
    true
  }

  @ReactMethod
  fun getCategories(promise: Promise) = db(promise) { dao ->
    JSONArray().apply { dao.categories().forEach { put(JSONObject().put("id", it.id).put("name", it.name)) } }.toString()
  }

  /** Resolves a flagged expense: "needs_review" -> real or duplicate, or "duplicate" -> real. */
  @ReactMethod
  fun resolveExpense(id: Double, duplicate: Boolean, promise: Promise) = db(promise) { dao ->
    val e = dao.expense(id.toLong()) ?: error("expense not found")
    dao.setStatus(e.id, if (duplicate) Status.DUPLICATE else if (e.reason != null) Status.COMPLETE else Status.NEEDS_REASON)
    true
  }

  /** Alerts from chosen apps that mention money but could not be read. */
  @ReactMethod
  fun getReview(promise: Promise) = db(promise) { dao ->
    JSONArray().apply {
      dao.needsReview().forEach { a ->
        // Re-read with today's parsers: alerts from before a format was added can be read now.
        val p = reparse(a.text)
        if (p is ParseResult.Received) {
          dao.setAlertResult(a.id, AlertResult.RECEIVED, null)
          return@forEach
        }
        val o = JSONObject().put("id", a.id).put("app", appLabel(a.appPackage)).put("text", a.text).put("receivedAt", a.receivedAt)
        if (p is ParseResult.Payment) o.put("amountPaisa", p.amountPaisa).put("payee", p.payee)
        put(o)
      }
    }.toString()
  }

  /** Stored alerts are "title\ntext"; parsers read the text alone. */
  private fun reparse(stored: String): ParseResult {
    val first = AlertParser.parse(stored.substringAfter('\n'))
    return if (first is ParseResult.Payment || first is ParseResult.Received) first else AlertParser.parse(stored)
  }

  @ReactMethod
  fun dismissAlert(id: Double, promise: Promise) = db(promise) { dao ->
    dao.setAlertResult(id.toLong(), AlertResult.DISMISSED, null)
    true
  }

  /** Saves a needs-review alert as an expense with the amount and payee the user read from it. */
  @ReactMethod
  fun addFromAlert(id: Double, amountPaisa: Double, payee: String, promise: Promise) = db(promise) { dao ->
    val a = dao.alert(id.toLong()) ?: error("alert not found")
    require(amountPaisa > 0 && payee.isNotBlank()) { "amount and payee are needed" }
    val expenseId = dao.insertExpense(
      Expense(
        amountPaisa = amountPaisa.toLong(),
        mySharePaisa = amountPaisa.toLong(),
        payee = payee.trim(),
        bank = appLabel(a.appPackage),
        paidAt = a.receivedAt,
        reference = null,
      ),
    )
    dao.setAlertResult(a.id, AlertResult.SAVED, expenseId)
    true
  }

  private fun appLabel(pkg: String): String =
    try {
      ctx.packageManager.run { getApplicationLabel(getApplicationInfo(pkg, 0)).toString() }
    } catch (e: PackageManager.NameNotFoundException) {
      pkg
    }

  /** Runs on the database thread and settles the promise either way. */
  private fun db(promise: Promise, work: (SpendlyDao) -> Any) = SpendlyDb.io.execute {
    try {
      promise.resolve(work(SpendlyDb.get(ctx).dao()))
    } catch (e: Exception) {
      promise.reject("db", e.message, e)
    }
  }
}

class SpendlyPackage : ReactPackage {
  override fun createNativeModules(ctx: ReactApplicationContext): List<NativeModule> = listOf(SpendlyModule(ctx))
  override fun createViewManagers(ctx: ReactApplicationContext): List<ViewManager<*, *>> = emptyList()
}
