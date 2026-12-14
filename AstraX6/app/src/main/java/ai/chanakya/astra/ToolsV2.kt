package ai.chanakya.astra

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

object ToolsV2 {
    fun qr(c: Context, uri: Uri): String {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, o) }
        require(o.outWidth > 0 && o.outHeight > 0)
        o.inJustDecodeBounds = false
        o.inSampleSize = 1
        while (maxOf(o.outWidth, o.outHeight) / o.inSampleSize > 1600) o.inSampleSize *= 2
        val b =
            requireNotNull(
                c.contentResolver.openInputStream(uri).use {
                    BitmapFactory.decodeStream(it, null, o)
                }
            )
        val pixels = IntArray(b.width * b.height)
        b.getPixels(pixels, 0, b.width, 0, 0, b.width, b.height)
        val source = RGBLuminanceSource(b.width, b.height, pixels)
        b.recycle()
        val raw =
            com.google.zxing.qrcode
                .QRCodeReader()
                .decode(BinaryBitmap(HybridBinarizer(source)))
                .text
        val u = Uri.parse(raw)
        val preview =
            when (u.scheme?.lowercase()) {
                "upi" -> "Payment request • verify payee and amount in your payment app."
                "http",
                "https" -> "Link host • " + u.host.orEmpty().take(120)
                else -> "Unverified QR content"
            }
        return preview + "\n\n" + Guardian.assess(raw) + "\nNo link opened or payment made."
    }

    private fun fetch(url: String): JSONObject {
        val c = URL(url).openConnection() as HttpsURLConnection
        try {
            c.instanceFollowRedirects = false
            c.connectTimeout = 8000
            c.readTimeout = 10000
            require(c.responseCode == 200)
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }

    fun weather(town: String): String {
        val place =
            fetch(
                    "https://geocoding-api.open-meteo.com/v1/search?name=" +
                        Uri.encode(town.take(100)) +
                        "&countryCode=IN&count=1"
                )
                .getJSONArray("results")
                .getJSONObject(0)
        val data =
            fetch(
                "https://api.open-meteo.com/v1/forecast?latitude=" +
                    place.getDouble("latitude") +
                    "&longitude=" +
                    place.getDouble("longitude") +
                    "&timezone=Asia%2FKolkata&current=temperature_2m&daily=precipitation_probability_max,temperature_2m_max&forecast_days=2"
            )
        val current = data.getJSONObject("current")
        val daily = data.getJSONObject("daily")
        return place.getString("name") +
            ", " +
            place.optString("admin1") +
            "\n" +
            current.getString("time").replace("T", " ") +
            " IST   •   " +
            current.getDouble("temperature_2m") +
            " °C\n\n" +
            (0..1).joinToString("\n") { j ->
                daily.getJSONArray("time").getString(j) +
                    "   " +
                    daily.getJSONArray("temperature_2m_max").getDouble(j) +
                    " °C max   •   " +
                    daily.getJSONArray("precipitation_probability_max").getInt(j) +
                    "% rain"
            } +
            "\n\nWeather data by Open-Meteo"
    }
}
