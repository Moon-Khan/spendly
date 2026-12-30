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
import org.json.JSONArray
import org.json.JSONObject

/** Bridge: React Native reads and writes everything through here, as JSON strings. */
class SpendlyModule(private val ctx: ReactApplicationContext) : ReactContextBaseJavaModule(ctx) {
  override fun getName() = "Spendly"

  @ReactMethod
  fun getInstalledApps(promise: Promise) {
    val pm = ctx.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val apps = pm.queryIntentActivities(launcher, PackageManager.MATCH_ALL)
      .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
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

  @ReactMethod
  fun getDebugAlerts(promise: Promise) = promise.resolve(Store.alerts(ctx).toString())

  @ReactMethod
  fun clearDebugAlerts(promise: Promise) {
    Store.clearAlerts(ctx)
    promise.resolve(true)
  }
}

class SpendlyPackage : ReactPackage {
  override fun createNativeModules(ctx: ReactApplicationContext): List<NativeModule> = listOf(SpendlyModule(ctx))
  override fun createViewManagers(ctx: ReactApplicationContext): List<ViewManager<*, *>> = emptyList()
}
