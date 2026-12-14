package ai.chanakya.astra

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.*
import android.provider.Settings
import android.view.*

class FloatingOrb : Service() {
    companion object {
        var active = false
        var pending: Int? = null
    }

    private lateinit var wm: WindowManager
    private var orb: Orb? = null

    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        if (i?.action == "CLOSE" || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (orb != null) return START_NOT_STICKY
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel("orb", "Floating shortcuts", NotificationManager.IMPORTANCE_LOW)
        )
        val close =
            PendingIntent.getService(
                this,
                45,
                Intent(this, FloatingOrb::class.java).setAction("CLOSE"),
                PendingIntent.FLAG_IMMUTABLE,
            )
        startForeground(
            33,
            Notification.Builder(this, "orb")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("Chanakya shortcuts")
                .setContentText("Tap for voice • double tap for Vision")
                .addAction(Notification.Action.Builder(null, "Close orb", close).build())
                .build(),
        )
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val size = (resources.displayMetrics.density * 68).toInt()
        val p =
            WindowManager.LayoutParams(
                size,
                size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT,
            )
        p.gravity = Gravity.TOP or Gravity.LEFT
        p.y = size * 2
        val v = Orb(this)
        v.contentDescription = "Chanakya voice. Double tap for Vision. Hold for shortcuts."
        fun launch(n: Int) {
            pending = n
            runCatching {
                    startActivity(
                        Intent(this, MainActivity::class.java)
                            .addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                            )
                    )
                }
                .onFailure { pending = null }
        }
        var x = 0f
        var y = 0f
        val gestures =
            GestureDetector(
                this,
                object : GestureDetector.SimpleOnGestureListener() {
                    override fun onDown(e: MotionEvent): Boolean {
                        x = e.rawX - p.x
                        y = e.rawY - p.y
                        return true
                    }

                    override fun onScroll(
                        a: MotionEvent?,
                        b: MotionEvent,
                        dx: Float,
                        dy: Float,
                    ): Boolean {
                        val dm = resources.displayMetrics
                        p.x = (b.rawX - x).toInt().coerceIn(0, maxOf(0, dm.widthPixels - size))
                        p.y = (b.rawY - y).toInt().coerceIn(0, maxOf(0, dm.heightPixels - size))
                        if (v.isAttachedToWindow) wm.updateViewLayout(v, p)
                        return true
                    }

                    override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                        v.performClick()
                        return true
                    }

                    override fun onDoubleTap(e: MotionEvent): Boolean {
                        launch(1)
                        return true
                    }

                    override fun onLongPress(e: MotionEvent) {
                        launch(2)
                    }
                },
            )
        v.setOnClickListener { launch(0) }
        v.setOnTouchListener { _, e ->
            gestures.onTouchEvent(e)
            true
        }
        try {
            wm.addView(v, p)
            orb = v
            active = true
        } catch (e: Exception) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        active = false
        orb?.let { runCatching { wm.removeView(it) } }
        super.onDestroy()
    }
}
