package com.example.omr

import android.graphics.Bitmap
import android.graphics.Color
import androidx.camera.core.ImageProxy
import com.example.data.local.ExamEntity
import com.example.data.local.ExamItemEntity
import com.example.data.local.ScannedItemAnswer
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class GrayFrame(
    val width: Int,
    val height: Int,
    val luma: ByteArray
) {
    fun getPixel(x: Int, y: Int): Int {
        val cx = x.coerceIn(0, width - 1)
        val cy = y.coerceIn(0, height - 1)
        return luma[cy * width + cx].toInt() and 0xFF
    }
}

data class OmrScanOutput(
    val detectedCornersNormalized: List<Point2D>, // 4 corners in [0..1] camera preview space
    val decodedStrip: OmrSheetSpec.DecodedStrip?,
    val pageNumber: Int,
    val answers: List<ScannedItemAnswer>,
    val confidenceScore: Float,
    val hasAmbiguousBubbles: Boolean
)

object OmrProcessor {

    /**
     * Converts CameraX ImageProxy (YUV_420_888 Y-plane) to an upright GrayFrame.
     */
    fun imageProxyToGrayFrame(image: ImageProxy): GrayFrame {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val srcW = image.width
        val srcH = image.height
        val rot = image.imageInfo.rotationDegrees

        val raw = ByteArray(buffer.remaining())
        buffer.get(raw)

        // Downsample by 2 if frame is large (>960px) to keep real-time processing fast (~15-30fps)
        val step = if (max(srcW, srcH) > 960) 2 else 1
        val w = srcW / step
        val h = srcH / step

        fun readSrc(sx: Int, sy: Int): Byte {
            val idx = sy * rowStride + sx * pixelStride
            return if (idx in raw.indices) raw[idx] else 0
        }

        return when (rot) {
            90 -> {
                val out = ByteArray(w * h)
                for (y in 0 until h) {
                    val sy = y * step
                    for (x in 0 until w) {
                        val sx = x * step
                        // rotated (nx, ny) = (h - 1 - y, x) in width=h, height=w
                        val nx = h - 1 - y
                        val ny = x
                        out[ny * h + nx] = readSrc(sx, sy)
                    }
                }
                GrayFrame(h, w, out)
            }
            180 -> {
                val out = ByteArray(w * h)
                for (y in 0 until h) {
                    val sy = y * step
                    for (x in 0 until w) {
                        val sx = x * step
                        val nx = w - 1 - x
                        val ny = h - 1 - y
                        out[ny * w + nx] = readSrc(sx, sy)
                    }
                }
                GrayFrame(w, h, out)
            }
            270 -> {
                val out = ByteArray(w * h)
                for (y in 0 until h) {
                    val sy = y * step
                    for (x in 0 until w) {
                        val sx = x * step
                        val nx = y
                        val ny = w - 1 - x
                        out[ny * h + nx] = readSrc(sx, sy)
                    }
                }
                GrayFrame(h, w, out)
            }
            else -> {
                val out = ByteArray(w * h)
                for (y in 0 until h) {
                    val sy = y * step
                    for (x in 0 until w) {
                        out[y * w + x] = readSrc(x * step, sy)
                    }
                }
                GrayFrame(w, h, out)
            }
        }
    }

    fun bitmapToGrayFrame(bitmap: Bitmap): GrayFrame {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = ByteArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val luma = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)).toInt()
            out[i] = luma.coerceIn(0, 255).toByte()
        }
        return GrayFrame(w, h, out)
    }

    /**
     * Full OMR pipeline:
     * 1. Adaptive local thresholding via integral image
     * 2. Bullseye corner marker detection across 4 quadrants
     * 3. Perspective homography mapping
     * 4. Calibration & binary metadata strip decoding
     * 5. Circular bubble shading classification
     */
    fun processFrame(
        frame: GrayFrame,
        exam: ExamEntity,
        items: List<ExamItemEntity>
    ): OmrScanOutput? {
        val binary = adaptiveThreshold(frame)
        val corners = detectFourBullseyeCorners(frame, binary) ?: return null
        val (tl, tr, bl, br) = corners
        if (!Homography.isValidQuad(tl, tr, bl, br)) return null

        val homography = Homography.fromUnitSquareToQuad(tl, tr, bl, br) ?: return null

        // Sample 32-cell metadata + calibration strip
        val stripLumas = FloatArray(OmrSheetSpec.BARCODE_CELL_COUNT) { idx ->
            val u = OmrSheetSpec.barcodeCellU(idx)
            samplePatchMean(frame, homography, u, OmrSheetSpec.BARCODE_CENTER_V, 0.004f)
        }
        val blackRef = (stripLumas[0] + stripLumas[31]) / 2f
        val whiteRef = (stripLumas[1] + stripLumas[30]) / 2f
        val contrast = whiteRef - blackRef
        if (contrast < 22f) return null

        val midThreshold = (blackRef + whiteRef) / 2f
        val bits = BooleanArray(OmrSheetSpec.BARCODE_CELL_COUNT) { idx ->
            stripLumas[idx] < midThreshold
        }
        val decoded = OmrSheetSpec.decodeStripBits(bits)
        val pageNumber = if (decoded != null && decoded.isChecksumValid) {
            decoded.pageNumber
        } else 1

        // Read bubbles for the items belonging to this page
        val startIdx = (pageNumber - 1) * OmrSheetSpec.ITEMS_PER_PAGE
        val endIdx = (startIdx + OmrSheetSpec.ITEMS_PER_PAGE).coerceAtMost(exam.itemCount)
        if (startIdx >= exam.itemCount) return null

        val sortedItems = items.sortedBy { it.itemNumber }
        val answers = mutableListOf<ScannedItemAnswer>()
        var ambiguousCount = 0

        val normRadiusU = OmrSheetSpec.BUBBLE_RADIUS_PT / OmrSheetSpec.FRAME_WIDTH
        val normRadiusV = OmrSheetSpec.BUBBLE_RADIUS_PT / OmrSheetSpec.FRAME_HEIGHT

        for (globalIdx in startIdx until endIdx) {
            val idxOnPage = globalIdx - startIdx
            val itemNum = globalIdx + 1
            val itemMeta = sortedItems.getOrNull(globalIdx)
            val isTf = itemMeta?.questionType == "TF"

            val options = when {
                isTf -> OmrSheetSpec.OPTION_LETTERS_TF
                exam.optionType == "MC_5" -> OmrSheetSpec.OPTION_LETTERS_5
                else -> OmrSheetSpec.OPTION_LETTERS_4
            }

            // Local paper white baseline sampled right beside item number
            val (lblU, lblV) = OmrSheetSpec.labelPosition(idxOnPage)
            val localPaper = max(
                whiteRef,
                samplePatchMean(frame, homography, (lblU + 0.036f), lblV, 0.005f)
            )
            val denom = (localPaper - blackRef).coerceAtLeast(28f)

            val fillScores = options.mapIndexed { optIdx, letter ->
                val (bu, bv) = OmrSheetSpec.itemPosition(idxOnPage, optIdx)
                val interior = sampleDiskMean(frame, homography, bu, bv, normRadiusU * 0.58f, normRadiusV * 0.58f)
                val score = ((localPaper - interior) / denom).coerceIn(0f, 1.2f)
                letter to score
            }

            val strong = fillScores.filter { it.second >= 0.42f }
            val borderline = fillScores.filter { it.second in 0.25f..0.419f }

            val (selected, status, conf) = when {
                strong.size == 1 -> {
                    val top = strong.first()
                    val secondHighest = fillScores.filter { it.first != top.first }.maxOfOrNull { it.second } ?: 0f
                    if (top.second - secondHighest < 0.14f && secondHighest >= 0.30f) {
                        ambiguousCount++
                        Triple(listOf(top.first), "AMBIGUOUS", 0.55f)
                    } else {
                        Triple(listOf(top.first), "OK", (top.second * 1.1f).coerceIn(0.6f, 1f))
                    }
                }
                strong.size > 1 -> {
                    ambiguousCount++
                    Triple(strong.map { it.first }, "MULTIPLE", 0.4f)
                }
                borderline.isNotEmpty() -> {
                    ambiguousCount++
                    val best = borderline.maxByOrNull { it.second }!!
                    Triple(listOf(best.first), "AMBIGUOUS", 0.45f)
                }
                else -> Triple(emptyList(), "BLANK", 0.85f)
            }

            answers.add(
                ScannedItemAnswer(
                    itemNumber = itemNum,
                    selectedOptions = selected,
                    status = status,
                    confidence = conf
                )
            )
        }

        val normCorners = listOf(tl, tr, bl, br).map {
            Point2D(it.x / frame.width.toFloat(), it.y / frame.height.toFloat())
        }

        return OmrScanOutput(
            detectedCornersNormalized = normCorners,
            decodedStrip = decoded,
            pageNumber = pageNumber,
            answers = answers,
            confidenceScore = if (decoded?.isChecksumValid == true) 0.95f else 0.72f,
            hasAmbiguousBubbles = ambiguousCount > 0
        )
    }

    private fun adaptiveThreshold(frame: GrayFrame): BooleanArray {
        val w = frame.width
        val h = frame.height
        val integral = IntArray((w + 1) * (h + 1))

        for (y in 0 until h) {
            var rowSum = 0
            val srcRow = y * w
            val prevRow = y * (w + 1)
            val curRow = (y + 1) * (w + 1)
            for (x in 0 until w) {
                rowSum += frame.luma[srcRow + x].toInt() and 0xFF
                integral[curRow + x + 1] = integral[prevRow + x + 1] + rowSum
            }
        }

        val r = (min(w, h) / 24).coerceIn(8, 22)
        val binary = BooleanArray(w * h)
        for (y in 0 until h) {
            val y1 = (y - r).coerceAtLeast(0)
            val y2 = (y + r).coerceAtMost(h - 1)
            for (x in 0 until w) {
                val x1 = (x - r).coerceAtLeast(0)
                val x2 = (x + r).coerceAtMost(w - 1)
                val count = (x2 - x1 + 1) * (y2 - y1 + 1)
                val sum = integral[(y2 + 1) * (w + 1) + (x2 + 1)] -
                    integral[y1 * (w + 1) + (x2 + 1)] -
                    integral[(y2 + 1) * (w + 1) + x1] +
                    integral[y1 * (w + 1) + x1]
                val mean = sum / count
                val pix = frame.luma[y * w + x].toInt() and 0xFF
                // true = dark/ink
                binary[y * w + x] = pix < (mean - 14)
            }
        }
        return binary
    }

    private data class QuadCorners(val tl: Point2D, val tr: Point2D, val bl: Point2D, val br: Point2D)

    private fun detectFourBullseyeCorners(frame: GrayFrame, binary: BooleanArray): QuadCorners? {
        val w = frame.width
        val h = frame.height
        val halfW = w / 2
        val halfH = h / 2

        val tl = findBullseyeInRegion(binary, w, h, 8, halfW, 8, halfH) ?: return null
        val tr = findBullseyeInRegion(binary, w, h, halfW, w - 8, 8, halfH) ?: return null
        val bl = findBullseyeInRegion(binary, w, h, 8, halfW, halfH, h - 8) ?: return null
        val br = findBullseyeInRegion(binary, w, h, halfW, w - 8, halfH, h - 8) ?: return null

        return QuadCorners(tl, tr, bl, br)
    }

    /**
     * Searches for concentric bullseye square signature [DARK, LIGHT, DARK, LIGHT, DARK]
     * horizontally and confirms vertically.
     */
    private fun findBullseyeInRegion(
        binary: BooleanArray,
        w: Int,
        h: Int,
        xStart: Int,
        xEnd: Int,
        yStart: Int,
        yEnd: Int
    ): Point2D? {
        val candidates = mutableListOf<Point2D>()

        for (y in yStart until yEnd step 2) {
            val rowOffset = y * w
            var x = xStart
            while (x < xEnd) {
                if (!binary[rowOffset + x]) {
                    x++
                    continue
                }
                // Run 0: Dark outer left
                val r0Start = x
                while (x < xEnd && binary[rowOffset + x]) x++
                val d0 = x - r0Start
                if (d0 < 1) continue

                // Run 1: Light ring left
                val r1Start = x
                while (x < xEnd && !binary[rowOffset + x]) x++
                val l1 = x - r1Start
                if (l1 < 1) continue

                // Run 2: Dark center
                val r2Start = x
                while (x < xEnd && binary[rowOffset + x]) x++
                val d2 = x - r2Start
                if (d2 < 2) continue

                // Run 3: Light ring right
                val r3Start = x
                while (x < xEnd && !binary[rowOffset + x]) x++
                val l3 = x - r3Start
                if (l3 < 1) continue

                // Run 4: Dark outer right
                val r4Start = x
                while (x < xEnd && binary[rowOffset + x]) x++
                val d4 = x - r4Start
                if (d4 < 1) continue

                val totalSpan = d0 + l1 + d2 + l3 + d4
                if (totalSpan !in 10..95) continue

                // Proportions check for our 5:3.5:7:3.5:5 bullseye marker
                val ratioOk = abs(d0 - d4) <= max(3, d2) &&
                    abs(l1 - l3) <= max(3, d2) &&
                    d2 >= min(l1, l3)
                if (!ratioOk) continue

                val cx = (r2Start + r2Start + d2) / 2
                // Verify vertical bullseye profile at cx
                if (verifyVerticalBullseye(binary, w, h, cx, y, totalSpan)) {
                    candidates.add(Point2D(cx.toFloat(), y.toFloat()))
                }
            }
        }

        if (candidates.isEmpty()) return null
        // Cluster nearby detections and pick the densest cluster
        val bestCluster = clusterCandidates(candidates)
        val avgX = bestCluster.map { it.x }.average().toFloat()
        val avgY = bestCluster.map { it.y }.average().toFloat()
        return Point2D(avgX, avgY)
    }

    private fun verifyVerticalBullseye(
        binary: BooleanArray,
        w: Int,
        h: Int,
        cx: Int,
        cy: Int,
        expectedSpan: Int
    ): Boolean {
        val maxHalf = (expectedSpan * 0.75f).roundToInt().coerceAtLeast(8)
        if (!binary[cy * w + cx]) return false

        // Walk up through center dark -> light ring -> outer dark
        var y = cy
        while (y > 0 && cy - y < maxHalf && binary[y * w + cx]) y--
        val upDarkCenter = cy - y
        var lightStart = y
        while (y > 0 && cy - y < maxHalf && !binary[y * w + cx]) y--
        val upLight = lightStart - y
        var outerStart = y
        while (y > 0 && cy - y < maxHalf && binary[y * w + cx]) y--
        val upOuter = outerStart - y
        if (upLight < 1 || upOuter < 1) return false

        // Walk down
        y = cy
        while (y < h - 1 && y - cy < maxHalf && binary[y * w + cx]) y++
        val downDarkCenter = y - cy
        lightStart = y
        while (y < h - 1 && y - cy < maxHalf && !binary[y * w + cx]) y++
        val downLight = y - lightStart
        outerStart = y
        while (y < h - 1 && y - cy < maxHalf && binary[y * w + cx]) y++
        val downOuter = y - outerStart
        if (downLight < 1 || downOuter < 1) return false

        val vSpan = upDarkCenter + downDarkCenter + upLight + downLight + upOuter + downOuter
        return vSpan in (expectedSpan / 2)..(expectedSpan * 2)
    }

    private fun clusterCandidates(points: List<Point2D>): List<Point2D> {
        var best = listOf(points.first())
        for (seed in points) {
            val near = points.filter { hypot((it.x - seed.x).toDouble(), (it.y - seed.y).toDouble()) < 16.0 }
            if (near.size > best.size) best = near
        }
        return best
    }

    private fun samplePatchMean(
        frame: GrayFrame,
        h: Homography,
        cu: Float,
        cv: Float,
        halfSpan: Float
    ): Float {
        var sum = 0f
        var count = 0
        for (du in -1..1) {
            for (dv in -1..1) {
                val pt = h.map(cu + du * halfSpan * 0.5f, cv + dv * halfSpan * 0.5f)
                sum += frame.getPixel(pt.x.roundToInt(), pt.y.roundToInt())
                count++
            }
        }
        return sum / count
    }

    private fun sampleDiskMean(
        frame: GrayFrame,
        h: Homography,
        cu: Float,
        cv: Float,
        ru: Float,
        rv: Float
    ): Float {
        var sum = 0f
        var count = 0
        for (iy in -2..2) {
            for (ix in -2..2) {
                val nx = ix / 2f
                val ny = iy / 2f
                if (nx * nx + ny * ny <= 1.05f) {
                    val pt = h.map(cu + nx * ru, cv + ny * rv)
                    sum += frame.getPixel(pt.x.roundToInt(), pt.y.roundToInt())
                    count++
                }
            }
        }
        return sum / count.coerceAtLeast(1)
    }
}
