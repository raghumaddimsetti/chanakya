package ai.chanakya.astra

import android.app.*
import android.content.*
import android.graphics.*
import android.hardware.display.*
import android.media.ImageReader
import android.media.projection.*
import android.os.*
import android.util.Base64
import java.io.ByteArrayOutputStream

class ScreenGuide : Service() {
    companion object {
        var image: String? = null
        var expires = 0L
        var capturing = false

        fun take(): String? {
            val data = image
            image = null
            return data.takeIf { SystemClock.elapsedRealtime() < expires }
        }
    }

    private val h = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var done = false

    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        if (i?.action == "CANCEL" || i == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (capturing) return START_NOT_STICKY
        capturing = true
        image = null
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel("screen", "Screen assistant", NotificationManager.IMPORTANCE_LOW)
        )
        val cancel =
            PendingIntent.getService(
                this,
                76,
                Intent(this, ScreenGuide::class.java).setAction("CANCEL"),
                PendingIntent.FLAG_IMMUTABLE,
            )
        startForeground(
            44,
            Notification.Builder(this, "screen")
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentTitle("One capture in 5 seconds")
                .addAction(Notification.Action.Builder(null, "Cancel", cancel).build())
                .build(),
        )
        try {
            val data = requireNotNull(i.getParcelableExtra<Intent>("grant"))
            val mp =
                requireNotNull(
                    (getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager)
                        .getMediaProjection(Activity.RESULT_OK, data)
                )
            projection = mp
            mp.registerCallback(
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        stopSelf()
                    }
                },
                h,
            )
            val dm = resources.displayMetrics
            val scale = minOf(1f, 1400f / maxOf(dm.widthPixels, dm.heightPixels))
            val w = (dm.widthPixels * scale).toInt()
            val height = (dm.heightPixels * scale).toInt()
            h.postDelayed(
                {
                    try {
                        val r = ImageReader.newInstance(w, height, PixelFormat.RGBA_8888, 2)
                        reader = r
                        r.setOnImageAvailableListener(
                            { source ->
                                if (!done)
                                    try {
                                        source.acquireLatestImage()?.use { frame ->
                                            done = true
                                            val plane = frame.planes[0]
                                            val padded =
                                                Bitmap.createBitmap(
                                                    plane.rowStride / plane.pixelStride,
                                                    height,
                                                    Bitmap.Config.ARGB_8888,
                                                )
                                            padded.copyPixelsFromBuffer(plane.buffer)
                                            val crop = Bitmap.createBitmap(padded, 0, 0, w, height)
                                            val output = ByteArrayOutputStream()
                                            crop.compress(Bitmap.CompressFormat.JPEG, 80, output)
                                            if (crop !== padded) crop.recycle()
                                            padded.recycle()
                                            image =
                                                Base64.encodeToString(
                                                    output.toByteArray(),
                                                    Base64.NO_WRAP,
                                                )
                                            expires = SystemClock.elapsedRealtime() + 60000
                                            Handler(Looper.getMainLooper())
                                                .postDelayed(
                                                    {
                                                        if (
                                                            SystemClock.elapsedRealtime() >= expires
                                                        )
                                                            image = null
                                                    },
                                                    60500,
                                                )
                                            android.widget.Toast.makeText(
                                                    this,
                                                    "Return to Chanakya to review the capture",
                                                    android.widget.Toast.LENGTH_LONG,
                                                )
                                                .show()
                                            stopSelf()
                                        }
                                    } catch (e: Exception) {
                                        stopSelf()
                                    }
                            },
                            h,
                        )
                        display =
                            mp.createVirtualDisplay(
                                "Single frame",
                                w,
                                height,
                                dm.densityDpi,
                                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                                r.surface,
                                null,
                                h,
                            )
                    } catch (e: Exception) {
                        stopSelf()
                    }
                },
                5000,
            )
            h.postDelayed({ stopSelf() }, 12000)
        } catch (e: Exception) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        display?.release()
        reader?.close()
        projection?.stop()
        capturing = false
        super.onDestroy()
    }
}
