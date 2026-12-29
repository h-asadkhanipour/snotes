package app.snotes

// Pixel code for the card scan passes. It works on plain IntArrays so it can be unit tested on the JVM;
// the thin Bitmap wrappers are in CardOcr.kt.

/** ARGB pixels to gray values 0-255 (the weights add up to 256). */
fun grayscale(argb: IntArray): IntArray = IntArray(argb.size) {
    val c = argb[it]
    (77 * ((c shr 16) and 0xFF) + 150 * ((c shr 8) and 0xFF) + 29 * (c and 0xFF)) shr 8
}

/** Min-max stretch to 0-255 after cutting 1% of the pixels at each end. A flat image is returned as it is. */
fun stretchContrast(gray: IntArray): IntArray {
    if (gray.isEmpty()) return gray.copyOf()
    val hist = IntArray(256)
    for (v in gray) hist[v.coerceIn(0, 255)]++
    val n = gray.size.toLong()
    var cum = 0L
    var lo = 0
    var hi = 255
    var loFound = false
    var hiFound = false
    for (v in 0..255) {
        cum += hist[v]
        if (!loFound && cum * 100 > n) {
            lo = v
            loFound = true
        }
        if (!hiFound && cum * 100 >= n * 99) {
            hi = v
            hiFound = true
        }
    }
    if (hi <= lo) return gray.copyOf()
    return IntArray(gray.size) { ((gray[it] - lo) * 255 / (hi - lo)).coerceIn(0, 255) }
}

fun invert(gray: IntArray): IntArray = IntArray(gray.size) { 255 - gray[it] }

/**
 * Black (0) where a pixel is darker than the mean of its window minus [offset], else white (255).
 * The window reaches [radius] pixels in each direction and is cut at the edges.
 */
fun adaptiveThreshold(gray: IntArray, width: Int, height: Int, radius: Int, offset: Int): IntArray {
    val stride = width + 1
    // The sums may wrap around in an Int; a window sum is a difference of sums and stays right.
    val integral = IntArray(stride * (height + 1))
    for (y in 0 until height) {
        var rowSum = 0
        for (x in 0 until width) {
            rowSum += gray[y * width + x]
            integral[(y + 1) * stride + x + 1] = integral[y * stride + x + 1] + rowSum
        }
    }
    val out = IntArray(gray.size)
    for (y in 0 until height) {
        val y0 = maxOf(0, y - radius)
        val y1 = minOf(height, y + radius + 1)
        for (x in 0 until width) {
            val x0 = maxOf(0, x - radius)
            val x1 = minOf(width, x + radius + 1)
            val sum = integral[y1 * stride + x1] - integral[y0 * stride + x1] -
                integral[y1 * stride + x0] + integral[y0 * stride + x0]
            val mean = sum / ((x1 - x0) * (y1 - y0))
            out[y * width + x] = if (gray[y * width + x] < mean - offset) 0 else 255
        }
    }
    return out
}

/**
 * The box [left, top, right, bottom] around all lines, enlarged by [margin] (a fraction of the box size)
 * and clamped to the image. Null when there are no lines.
 */
fun unionBox(lines: List<OcrLine>, width: Int, height: Int, margin: Double): IntArray? {
    if (lines.isEmpty()) return null
    var l = Int.MAX_VALUE
    var t = Int.MAX_VALUE
    var r = Int.MIN_VALUE
    var b = Int.MIN_VALUE
    for (line in lines) {
        l = minOf(l, line.left)
        t = minOf(t, line.top)
        r = maxOf(r, line.right)
        b = maxOf(b, line.bottom)
    }
    val mx = ((r - l) * margin).toInt()
    val my = ((b - t) * margin).toInt()
    return intArrayOf(maxOf(0, l - mx), maxOf(0, t - my), minOf(width, r + mx), minOf(height, b + my))
}
