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
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File

private const val SCAN_DIR = "scan"
private const val SCAN_NAME = "card.jpg"
private const val SCAN_AUTHORITY = "app.snotes.scan"
private const val MAX_SIDE = 2000
private const val MAX_SIDE_FULL = 3000
private const val CROP_LIMIT = 0.7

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

private fun scaleTo(bmp: Bitmap, maxSide: Int): Bitmap {
    val side = maxOf(bmp.width, bmp.height)
    if (side <= maxSide) return bmp
    val ratio = maxSide.toDouble() / side
    return Bitmap.createScaledBitmap(
        bmp,
        maxOf(1, (bmp.width * ratio).toInt()),
        maxOf(1, (bmp.height * ratio).toInt()),
        true,
    )
}

private fun decodeScaled(file: File, maxSide: Int): Bitmap? {
    if (!file.exists() || file.length() == 0L) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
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
    val upright = if (degrees == 0f) {
        bmp
    } else {
        val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(degrees) }, true)
        if (rotated !== bmp) bmp.recycle()
        rotated
    }
    val scaled = scaleTo(upright, maxSide)
    if (scaled !== upright) upright.recycle()
    return scaled
}

private fun pixelsOf(bmp: Bitmap): IntArray {
    val pixels = IntArray(bmp.width * bmp.height)
    bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
    return pixels
}

private fun grayBitmap(gray: IntArray, width: Int, height: Int): Bitmap {
    val colors = IntArray(gray.size) { (0xFF shl 24) or (gray[it].coerceIn(0, 255) * 0x010101) }
    return Bitmap.createBitmap(colors, width, height, Bitmap.Config.ARGB_8888)
}

/** A new bitmap: 0 = contrast stretched, 1 = inverted, 2 = adaptive black and white. */
private fun variant(kind: Int, src: Bitmap): Bitmap {
    val w = src.width
    val h = src.height
    val stretched = stretchContrast(grayscale(pixelsOf(src)))
    val out = when (kind) {
        0 -> stretched
        1 -> invert(stretched)
        else -> adaptiveThreshold(stretched, w, h, maxOf(8, minOf(w, h) / 40), 8)
    }
    return grayBitmap(out, w, h)
}

/** Crops [full] to [box] given in the coordinates of [small]; null when too small or on any failure. */
private fun cropTo(full: Bitmap, box: IntArray, small: Bitmap): Bitmap? = try {
    val sx = full.width.toDouble() / small.width
    val sy = full.height.toDouble() / small.height
    val left = (box[0] * sx).toInt().coerceIn(0, full.width - 1)
    val top = (box[1] * sy).toInt().coerceIn(0, full.height - 1)
    val right = (box[2] * sx).toInt().coerceIn(left + 1, full.width)
    val bottom = (box[3] * sy).toInt().coerceIn(top + 1, full.height)
    if (right - left < 64 || bottom - top < 64) null else Bitmap.createBitmap(full, left, top, right - left, bottom - top)
} catch (e: Throwable) {
    null
}

private class Pass(val text: String, val lines: List<OcrLine>)

/** One recognizer pass on the worker thread; null when it failed. */
private fun readPass(recognizer: TextRecognizer, bmp: Bitmap): Pass? = try {
    val read = Tasks.await(recognizer.process(InputImage.fromBitmap(bmp, 0)))
    val lines = ArrayList<OcrLine>()
    var total = 0
    for (block in read.textBlocks) {
        for (line in block.lines) {
            total++
            val box = line.boundingBox ?: continue
            lines.add(OcrLine(line.text, box.left, box.top, box.right, box.bottom))
        }
    }
    Pass(if (lines.isEmpty() || lines.size < total) read.text else orderLines(lines), lines)
} catch (e: Throwable) {
    null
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
        var full: Bitmap? = null
        var decoded: Bitmap? = null
        try {
            full = try {
                decodeScaled(file, MAX_SIDE_FULL)
            } catch (e: OutOfMemoryError) {
                null
            }
            val f = full
            decoded = if (f != null) scaleTo(f, MAX_SIDE) else decodeScaled(file, MAX_SIDE)
        } catch (e: Throwable) {
            decoded = null
        } finally {
            file.delete()
        }
        val base = decoded
        if (base == null) {
            full?.recycle()
            main.post { onDone(null) }
            return@Thread
        }
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val results = ArrayList<ScanResult>()
        var cropped: Bitmap? = null
        try {
            val first = readPass(recognizer, base)
            if (first != null) results.add(parseCardText(first.text))
            // Crop the full-size photo to the text found in pass 1, when that is much smaller than the photo.
            val f = full
            if (first != null && f != null && !scanComplete(pickBest(results))) {
                val box = unionBox(first.lines, base.width, base.height, 0.05)
                if (box != null) {
                    val covered = (box[2] - box[0]).toDouble() * (box[3] - box[1]) /
                        (base.width.toDouble() * base.height)
                    if (covered < CROP_LIMIT) cropped = cropTo(f, box, base)
                }
            }
            if (f != null && f !== base) f.recycle()
            val src = cropped ?: base
            val kinds = if (cropped != null) listOf(-1, 0, 1, 2) else listOf(0, 1, 2)
            for (kind in kinds) {
                if (scanComplete(pickBest(results))) break
                var pass: Bitmap? = null
                try {
                    pass = if (kind < 0) src else variant(kind, src)
                    val read = readPass(recognizer, pass)
                    if (read != null) results.add(parseCardText(read.text))
                } catch (e: Throwable) {
                    // This pass failed; the others still run.
                } finally {
                    if (pass != null && pass !== src) pass.recycle()
                }
            }
        } catch (e: Throwable) {
            // Keep whatever the finished passes found.
        } finally {
            try {
                recognizer.close()
            } catch (e: Throwable) {
            }
            cropped?.recycle()
            full?.recycle()
            base.recycle()
        }
        val best = if (results.isEmpty()) null else pickBest(results)
        main.post { onDone(usable(best)) }
    }.start()
}

/** Deletes any leftover scan photo. */
fun sweepScanFiles(context: Context) {
    try {
        File(context.cacheDir, SCAN_DIR).listFiles()?.forEach { it.delete() }
    } catch (e: Exception) {
    }
}
