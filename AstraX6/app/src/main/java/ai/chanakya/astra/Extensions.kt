package ai.chanakya.astra
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.graphics.Bitmap
import android.util.Base64
import java.io.ByteArrayOutputStream
object Extensions {
 fun camera(a:Activity){a.startActivityForResult(Intent(MediaStore.ACTION_IMAGE_CAPTURE),83)}
 fun thumbnail(data:Intent):String {val b=data.extras?.get("data") as? Bitmap ?: error("No photo returned");val out=ByteArrayOutputStream();b.compress(Bitmap.CompressFormat.JPEG,85,out);return Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP)}
 fun home(a:Activity){a.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://home.google.com/")))}
}
