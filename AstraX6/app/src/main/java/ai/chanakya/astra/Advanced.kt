package ai.chanakya.astra

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
import java.io.ByteArrayOutputStream

object Advanced {
    fun unlock(a: Activity, request: Int = 81) {
        val km = a.getSystemService(KeyguardManager::class.java)
        if (km == null || !km.isDeviceSecure) {
            Toast.makeText(a, "Set a secure device lock first", Toast.LENGTH_LONG).show()
            return
        }
        a.startActivityForResult(
            km.createConfirmDeviceCredentialIntent(
                "Chanakya private memory",
                "Confirm your device credential",
            ),
            request,
        )
    }

    fun pick(a: Activity) {
        a.startActivityForResult(
            Intent(Intent.ACTION_OPEN_DOCUMENT)
                .setType("image/*")
                .addCategory(Intent.CATEGORY_OPENABLE),
            82,
        )
    }

    fun image(a: Activity, data: Intent): String {
        val uri = requireNotNull(data.data)
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        a.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, opts) }
        require(opts.outWidth > 0 && opts.outHeight > 0)
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / sample > 1600) sample *= 2
        val bmp =
            a.contentResolver.openInputStream(uri).use {
                BitmapFactory.decodeStream(
                    it,
                    null,
                    BitmapFactory.Options().apply { inSampleSize = sample },
                )
            } ?: error("Invalid image")
        val out = ByteArrayOutputStream()
        try {
            bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
        } finally {
            bmp.recycle()
        }
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
