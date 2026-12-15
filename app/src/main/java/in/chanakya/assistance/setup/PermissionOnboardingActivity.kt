package `in`.chanakya.assistance.setup

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import `in`.chanakya.assistance.R

class PermissionOnboardingActivity : ComponentActivity() {
    companion object {
        fun afterLogin(host: Activity) {
            val prefs = host.getSharedPreferences("permission_setup", MODE_PRIVATE)
            if (prefs.getBoolean("presented", false)) return
            host.startActivity(Intent(host, PermissionOnboardingActivity::class.java))
            prefs.edit().putBoolean("presented", true).apply()
        }
    }

    private val manager by lazy { PermissionManager(this) }
    private var index = 0
    private var pending = false
    private var reviewing = false
    private var manual = false
    private var notice = 0
    private val step get() = manager.steps.getOrNull(index)
    private val runtime = registerForActivityResult(ActivityResultContracts.RequestPermission()) { verify() }
    private val external = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { verify() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.permission_onboarding)
        findViewById<View>(R.id.setup_root).setOnApplyWindowInsetsListener { v, i ->
            v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom)
            i
        }
        index = savedInstanceState?.getInt("step")?.coerceIn(0,manager.steps.size) ?: 0
        pending = savedInstanceState?.getBoolean("pending") == true
        reviewing = savedInstanceState?.getBoolean("reviewing") == true
        manual = savedInstanceState?.getBoolean("manual") == true
        findViewById<Button>(R.id.setup_allow).setOnClickListener { request() }
        findViewById<Button>(R.id.setup_skip).setOnClickListener { if (!pending) advance() }
        findViewById<Button>(R.id.setup_confirm).setOnClickListener {
            if (!pending && step == Step.START) { manual = true; advance() }
        }
        findViewById<Button>(R.id.setup_finish).setOnClickListener { finish() }
        render()
    }

    override fun onResume() {
        super.onResume()
        // OEM Settings screens sometimes return before the permission state changes.
        if (pending) verify() else render()
    }

    override fun onSaveInstanceState(out: Bundle) {
        out.putInt("step", index)
        out.putBoolean("pending", pending)
        out.putBoolean("reviewing", reviewing)
        out.putBoolean("manual", manual)
        super.onSaveInstanceState(out)
    }

    private fun request() {
        val current = step ?: return
        if (pending) return
        if (manager.granted(current)) { advance(); return }
        pending = true
        notice = 0
        render()
        val permission = current.permission
        if (permission != null && !manager.useSettings(current)) {
            manager.markRequested(permission)
            if (runCatching { runtime.launch(permission) }.isSuccess) return
        }
        for (intent in manager.settings(current)) {
            if (runCatching { external.launch(intent) }.isSuccess) return
        }
        pending = false
        notice = R.string.setup_unavailable
        render()
    }

    private fun verify() {
        if (!pending) return
        pending = false
        val current = step ?: return
        if (manager.granted(current)) advance()
        else {
            notice = if (current == Step.START) R.string.setup_manual else R.string.setup_denied
            render()
        }
    }

    private fun advance() {
        notice = 0
        index = if (reviewing) manager.steps.size else (index + 1).coerceAtMost(manager.steps.size)
        reviewing = false
        render()
        findViewById<ScrollView>(R.id.setup_root).scrollTo(0,0)
    }

    private fun state(s: Step) = when {
        s == Step.START -> if (manual) R.string.setup_reported else R.string.setup_manual
        manager.granted(s) -> R.string.setup_granted
        else -> R.string.setup_off
    }

    private fun render() {
        val current = step
        val list = findViewById<LinearLayout>(R.id.setup_list)
        list.removeAllViews()
        val allow = findViewById<Button>(R.id.setup_allow)
        val skip = findViewById<Button>(R.id.setup_skip)
        val confirm = findViewById<Button>(R.id.setup_confirm)
        val title = findViewById<TextView>(R.id.setup_heading)
        val body = findViewById<TextView>(R.id.setup_detail)
        val status = findViewById<TextView>(R.id.setup_status)
        val progress = findViewById<ProgressBar>(R.id.setup_progress)
        progress.max = manager.steps.size
        progress.progress = (index+1).coerceAtMost(progress.max)
        for (button in listOf(allow,skip,confirm)) {
            button.visibility = if (current == null) View.GONE else View.VISIBLE
            button.isEnabled = !pending
        }
        findViewById<Button>(R.id.setup_finish).setText(if(current == null) R.string.setup_done else R.string.setup_later)
        if (current == null) {
            title.setText(R.string.setup_review)
            body.setText(R.string.setup_review_hint)
            status.text = ""
            manager.steps.forEachIndexed { n, s ->
                list.addView(Button(this).apply {
                    isAllCaps = false
                    text = getString(s.title)+" • "+getString(state(s))
                    setOnClickListener { index=n; reviewing=true; notice=0; render()
                        this@PermissionOnboardingActivity.findViewById<ScrollView>(R.id.setup_root).scrollTo(0,0) }
                },LinearLayout.LayoutParams(-1,-2))
            }
            return
        }
        title.text = getString(R.string.setup_step,index+1,manager.steps.size,getString(current.title))
        body.text = getString(current.detail) + if(current == Step.START) "\n\n"+getString(manager.guide()) else ""
        val granted = manager.granted(current)
        status.setText(if (granted || notice == 0) state(current) else notice)
        allow.setText(when {
            granted -> R.string.setup_next
            manager.useSettings(current) -> R.string.setup_settings
            else -> R.string.setup_request
        })
        skip.visibility = if(granted) View.GONE else View.VISIBLE
        confirm.visibility = if(current == Step.START) View.VISIBLE else View.GONE
    }
}
