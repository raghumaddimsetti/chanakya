package ai.chanakya.astra

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView

class PermissionOnboarding : Activity() {
    companion object {
        fun open(a: Activity) {
            a.startActivity(Intent(a, PermissionOnboarding::class.java))
        }
        fun afterLogin(a: Activity) {
            if (!a.isFinishing && !a.isDestroyed &&
                !a.getSharedPreferences("permissionSetup", 0).getBoolean("finished", false)) open(a)
        }
    }

    private val manager by lazy { PermissionManager(this) }
    private val prefs by lazy { getSharedPreferences("permissionSetup", 0) }
    private var index = 0

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContentView(R.layout.permission_onboarding)
        index = (state?.getInt("index") ?: 0).coerceIn(0, manager.steps.size)
        findViewById<Button>(R.id.setup_finish).setOnClickListener {
            prefs.edit().putBoolean("finished", true).apply()
            finish()
        }
        findViewById<Button>(R.id.setup_next).setOnClickListener {
            index = (index + 1).coerceAtMost(manager.steps.size)
            render()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("index", index)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (code == 604) render()
    }

    private fun status(granted: Boolean?) = when (granted) {
        true -> "Enabled"
        false -> "Off"
        null -> "Manual check"
    }

    private fun render() {
        val steps = manager.steps
        val step = steps.getOrNull(index)
        val progress = findViewById<TextView>(R.id.setup_progress)
        val title = findViewById<TextView>(R.id.setup_title)
        val why = findViewById<TextView>(R.id.setup_reason)
        val state = findViewById<TextView>(R.id.setup_status)
        val action = findViewById<Button>(R.id.setup_action)
        val next = findViewById<Button>(R.id.setup_next)
        if (step == null) {
            progress.text = "Review"
            title.text = "Your choices"
            why.text = steps.joinToString("\n") { it.title + "  ·  " + status(manager.enabled(it)) }
            state.text = "You can review these choices in Smart permissions."
            action.visibility = View.GONE
            next.visibility = View.GONE
            return
        }
        val enabled = manager.enabled(step)
        val p = step.permission
        val settings = p != null && prefs.getBoolean(p, false) &&
            !shouldShowRequestPermissionRationale(p)
        progress.text = "Optional   •   ${index + 1} of ${steps.size}"
        title.text = step.title
        why.text = step.why
        state.text = status(enabled)
        next.text = if (enabled == true || step.kind == PermissionManager.Kind.OEM) "Continue" else "Skip"
        action.visibility = if (enabled == true) View.GONE else View.VISIBLE
        action.text = if (p == null || settings) "Open settings" else "Request permission"
        action.setOnClickListener {
            if (manager.enabled(step) == true) render()
            else if (!manager.request(step, settings)) state.text = "Unavailable here. You can skip this step."
            else if (p != null) prefs.edit().putBoolean(p, true).apply()
        }
    }
}
