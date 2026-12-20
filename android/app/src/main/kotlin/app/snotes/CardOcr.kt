package app.snotes

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.widget.Toast
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File

private const val SCAN_DIR = "scan"
private const val SCAN_NAME = "card.jpg"
private const val SCAN_AUTHORITY = "app.snotes.scan"
private const val MAX_SIDE = 2000

private fun scanFile(context: Context): File = File(File(context.cacheDir, SCAN_DIR), SCAN_NAME)

/** Serves only cacheDir/scan/card.jpg, so the camera app can write the photo there. */
class ScanPhotoProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val ctx = context ?: throw java.io.FileNotFoundException("no context")
        if (uri.authority != SCAN_AUTHORITY || uri.pathSegments != listOf(SCAN_NAME)) {
            throw java.io.FileNotFoundException("not served")
        }
        return ParcelFileDescriptor.open(scanFile(ctx), ParcelFileDescriptor.parseMode(mode))
    }

    override fun getType(uri: Uri): String = "image/jpeg"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}

/** Opens the system camera; the photo goes to cacheDir/scan/card.jpg. Returns false if it cannot start. */
fun startScan(activity: Activity, requestCode: Int): Boolean {
    val file = scanFile(activity)
    try {
        file.parentFile?.mkdirs()
        file.delete()
        file.createNewFile()
    } catch (e: Exception) {
        Toast.makeText(activity, R.string.scan_no_camera, Toast.LENGTH_LONG).show()
        return false
    }
    val uri = Uri.parse("content://$SCAN_AUTHORITY/$SCAN_NAME")
    val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        .putExtra(MediaStore.EXTRA_OUTPUT, uri)
        .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    intent.clipData = ClipData.newRawUri("", uri)
    return try {
        @Suppress("DEPRECATION")
        activity.startActivityForResult(intent, requestCode)
        true
    } catch (e: ActivityNotFoundException) {
        file.delete()
        Toast.makeText(activity, R.string.scan_no_camera, Toast.LENGTH_LONG).show()
        false
    }
}

private fun decodeScaled(file: File): Bitmap? {
    if (!file.exists() || file.length() == 0L) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val bmp = BitmapFactory.decodeFile(file.path, opts) ?: return null
    val degrees = try {
        when (ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } catch (e: Exception) {
        0f
    }
    if (degrees == 0f) return bmp
    val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(degrees) }, true)
    if (rotated !== bmp) bmp.recycle()
    return rotated
}

private fun usable(r: ScanResult?): ScanResult? {
    if (r == null) return null
    val any = !r.number.isNullOrEmpty() || !r.expiry.isNullOrEmpty() || !r.cvv.isNullOrEmpty() ||
        !r.sheba.isNullOrEmpty() || !r.owner.isNullOrEmpty()
    return if (any) r else null
}

/**
 * Reads the photo with the offline ML Kit recognizer. The file is always deleted and the
 * recognizer always closed. onDone runs on the main thread, with null when nothing was read.
 */
fun recognizeCard(context: Context, onDone: (ScanResult?) -> Unit) {
    val app = context.applicationContext
    val main = Handler(Looper.getMainLooper())
    val file = scanFile(app)
    Thread {
        val bmp = try {
            decodeScaled(file)
        } catch (e: Throwable) {
            null
        } finally {
            file.delete()
        }
        if (bmp == null) {
            main.post { onDone(null) }
            return@Thread
        }
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        var done = false
        fun finish(result: ScanResult?) {
            if (done) return
            done = true
            try {
                recognizer.close()
            } catch (e: Throwable) {
            }
            bmp.recycle()
            main.post { onDone(result) }
        }
        try {
            val task: Task<com.google.mlkit.vision.text.Text> = recognizer.process(InputImage.fromBitmap(bmp, 0))
            task.addOnSuccessListener { text ->
                val parsed = try {
                    parseCardText(text.text)
                } catch (e: Throwable) {
                    null
                }
                finish(usable(parsed))
            }.addOnFailureListener { finish(null) }
        } catch (e: Throwable) {
            finish(null)
        }
    }.start()
}

/** Deletes any leftover scan photo. */
fun sweepScanFiles(context: Context) {
    try {
        File(context.cacheDir, SCAN_DIR).listFiles()?.forEach { it.delete() }
    } catch (e: Exception) {
    }
}
