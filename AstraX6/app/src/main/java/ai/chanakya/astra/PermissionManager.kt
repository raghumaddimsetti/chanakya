package ai.chanakya.astra

import android.Manifest.permission.*
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

object OemDetector {
    fun identify(maker: String = Build.MANUFACTURER, brand: String = Build.BRAND): String? {
        val names = listOf(brand, maker).map { it.trim().lowercase() }
        return when {
            "realme" in names -> "Realme"
            names.any { it in listOf("xiaomi","redmi","poco") } -> "Xiaomi"
            names.any { it in listOf("vivo","iqoo") } -> "Vivo"
            "oppo" in names -> "Oppo"
            else -> null
        }
    }

    fun hint(name: String) = when (name) {
        "Xiaomi" -> "Settings → Apps → Permissions → Background autostart"
        "Vivo" -> "Settings → Apps → Special app access → Autostart, or iManager"
        else -> "Settings → Apps → Auto launch, or Phone Manager → App management"
    } + ". Find Chanakya and choose whether to allow it. Menu names vary. Search Settings for Auto start or Auto launch."
}

class PermissionManager(private val a: Activity) {
    enum class Kind { RUNTIME, OVERLAY, BATTERY, SHORTCUT, OEM }
    data class Step(val title: String, val why: String, val permission: String? = null,
                    val kind: Kind = Kind.RUNTIME)
    private val appUri = Uri.parse("package:" + a.packageName)
    private val declared = a.packageManager.getPackageInfo(a.packageName,
        PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().toSet()
    private val shortcut = ComponentName(a.packageName, "ai.chanakya.astra.VoiceShortcutService")
    private val vendor = OemDetector.identify()
    val steps = buildList {
        add(Step("Microphone", "Hear voice commands. Listening starts separately when you choose Talk or Hands-free.", RECORD_AUDIO))
        add(Step("Contacts", "Match spoken names such as Dad to saved phone numbers. You can use saved aliases instead.", READ_CONTACTS))
        add(Step("Phone calls", "Place voice-confirmed calls when voice calling is enabled. Skip to use the dialer.", CALL_PHONE))
        if (READ_PHONE_STATE in declared)
            add(Step("Phone state", "Allows access to call status. No automatic hang-up is enabled. Skip unless testing call state.", READ_PHONE_STATE))
        if (RECEIVE_SMS in declared)
            add(Step("Incoming SMS", "Pilot only. Allows access to incoming SMS, including private codes. Optional local scam checks only run after you enable Guardian SMS alerts.", RECEIVE_SMS))
        if (READ_SMS in declared)
            add(Step("SMS history", "Allows the local phone desk to read SMS including private messages. Skip to paste selected text manually.", READ_SMS))
        add(Step("Display over apps", "Allow floating controls over other apps. Choose Chanakya in the list if prompted.", kind = Kind.OVERLAY))
        add(Step("Battery management", "Optional for interrupted hands-free sessions. Allowing unrestricted operation can increase battery use and cannot guarantee uptime.", kind = Kind.BATTERY))
        if (runCatching { a.packageManager.getServiceInfo(shortcut, 0) }.isSuccess)
            add(Step("Accessibility shortcut", a.getString(R.string.shortcut_detail) +
                " Only enable Chanakya voice shortcut if you want this action. Assign the accessibility button if prompted.", kind = Kind.SHORTCUT))
        vendor?.let { add(Step("$it AutoStart", OemDetector.hint(it), kind = Kind.OEM)) }
    }

    // null means Android did not expose a reliable answer.
    fun enabled(s: Step): Boolean? = runCatching {
        when (s.kind) {
            Kind.RUNTIME -> a.checkSelfPermission(requireNotNull(s.permission)) == PackageManager.PERMISSION_GRANTED
            Kind.OVERLAY -> Settings.canDrawOverlays(a)
            Kind.BATTERY -> a.getSystemService(PowerManager::class.java)
                .isIgnoringBatteryOptimizations(a.packageName)
            Kind.SHORTCUT -> a.getSystemService(AccessibilityManager::class.java)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { it.resolveInfo.serviceInfo.let { info -> ComponentName(info.packageName, info.name) == shortcut } }
            Kind.OEM -> null
        }
    }.getOrNull()

    fun request(s: Step, appSettings: Boolean): Boolean {
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri)
        val choices = when (s.kind) {
            Kind.RUNTIME -> {
                if (!appSettings) return runCatching {
                    a.requestPermissions(arrayOf(requireNotNull(s.permission)), 604)
                    true
                }.getOrDefault(false)
                listOf(details)
            }
            Kind.OVERLAY -> listOf(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, appUri),
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            Kind.BATTERY -> buildList {
                if (REQUEST_IGNORE_BATTERY_OPTIMIZATIONS in declared)
                    add(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, appUri))
                add(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
            Kind.SHORTCUT -> listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            Kind.OEM -> listOf(Intent(Settings.ACTION_SETTINGS))
        }
        return (choices + Intent(Settings.ACTION_SETTINGS)).any {
            runCatching { a.startActivity(it); true }.getOrDefault(false)
        }
    }
}
