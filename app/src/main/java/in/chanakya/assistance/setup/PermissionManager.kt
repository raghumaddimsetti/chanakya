package `in`.chanakya.assistance.setup

import android.Manifest.permission.*
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import `in`.chanakya.assistance.R

enum class Step(val title: Int, val detail: Int, val permission: String? = null) {
    MIC(R.string.access_mic, R.string.why_mic, RECORD_AUDIO),
    CONTACTS(R.string.access_contacts, R.string.why_contacts, READ_CONTACTS),
    CALL(R.string.access_call, R.string.why_call, CALL_PHONE),
    STATE(R.string.access_state, R.string.why_state, READ_PHONE_STATE),
    RECEIVE(R.string.access_receive, R.string.why_receive, RECEIVE_SMS),
    SMS(R.string.access_sms, R.string.why_sms, READ_SMS),
    OVERLAY(R.string.access_overlay, R.string.why_overlay),
    BATTERY(R.string.access_battery, R.string.why_battery),
    SHORTCUT(R.string.shortcut_name, R.string.shortcut_description),
    START(R.string.access_start, R.string.why_start)
}

class PermissionManager(private val activity: Activity) {
    private val prefs = activity.getSharedPreferences("permission_setup", Context.MODE_PRIVATE)
    val oem = Oem.detect(Build.MANUFACTURER, Build.BRAND)
    val steps = Step.values().filter { it != Step.START || oem != null }
    private val appUri = Uri.fromParts("package", activity.packageName, null)

    fun granted(step: Step): Boolean = runCatching {
        when (step) {
            Step.OVERLAY -> Settings.canDrawOverlays(activity)
            Step.BATTERY -> activity.getSystemService(PowerManager::class.java)
                .isIgnoringBatteryOptimizations(activity.packageName)
            Step.SHORTCUT -> {
                val expected = ComponentName(activity, GuardShortcutService::class.java)
                activity.getSystemService(AccessibilityManager::class.java)
                    .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                    .any { ComponentName.unflattenFromString(it.id) == expected }
            }
            Step.START -> false // Android has no portable AutoStart status API.
            else -> activity.checkSelfPermission(requireNotNull(step.permission)) == PackageManager.PERMISSION_GRANTED
        }
    }.getOrDefault(false)

    fun guide(): Int = when (oem) {
        Oem.XIAOMI -> R.string.start_xiaomi
        Oem.VIVO -> R.string.start_vivo
        Oem.OPPO -> R.string.start_oppo
        Oem.REALME -> R.string.start_realme
        null -> R.string.why_start
    }

    fun useSettings(step: Step): Boolean {
        val p = step.permission ?: return true
        return prefs.getBoolean(p, false) && !activity.shouldShowRequestPermissionRationale(p)
    }

    fun markRequested(permission: String) = prefs.edit().putBoolean(permission, true).apply()

    fun settings(step: Step): List<Intent> {
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri)
        val general = Intent(Settings.ACTION_SETTINGS)
        return when (step) {
            Step.OVERLAY -> listOf(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, appUri),
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION), details)
            Step.BATTERY -> listOf(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, appUri),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), details)
            Step.SHORTCUT -> listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), general)
            Step.START -> listOf(general, details)
            else -> listOf(details, general)
        }
    }
}
