package com.example.omr

import kotlin.math.abs

data class Point2D(val x: Float, val y: Float)

/**
 * Pure Kotlin 3x3 Projective Homography solver (4-point DLT / Gaussian elimination).
 * Maps normalized sheet coordinates (u, v) in [0..1] to camera image coordinates (x, y).
 */
class Homography(private val h: DoubleArray) {

    fun map(u: Float, v: Float): Point2D {
        val du = u.toDouble()
        val dv = v.toDouble()
        val w = h[6] * du + h[7] * dv + h[8]
        if (abs(w) < 1e-9) return Point2D(0f, 0f)
        val x = (h[0] * du + h[1] * dv + h[2]) / w
        val y = (h[3] * du + h[4] * dv + h[5]) / w
        return Point2D(x.toFloat(), y.toFloat())
    }

    companion object {
        fun fromUnitSquareToQuad(
            tl: Point2D,
            tr: Point2D,
            bl: Point2D,
            br: Point2D
        ): Homography? {
            val src = listOf(
                Point2D(0f, 0f),
                Point2D(1f, 0f),
                Point2D(0f, 1f),
                Point2D(1f, 1f)
            )
            val dst = listOf(tl, tr, bl, br)
            return solve(src, dst)
        }

        fun solve(src: List<Point2D>, dst: List<Point2D>): Homography? {
            if (src.size != 4 || dst.size != 4) return null
            val a = Array(8) { DoubleArray(9) }

            for (i in 0 until 4) {
                val u = src[i].x.toDouble()
                val v = src[i].y.toDouble()
                val x = dst[i].x.toDouble()
                val y = dst[i].y.toDouble()

                val r1 = 2 * i
                a[r1][0] = u; a[r1][1] = v; a[r1][2] = 1.0
                a[r1][3] = 0.0; a[r1][4] = 0.0; a[r1][5] = 0.0
                a[r1][6] = -x * u; a[r1][7] = -x * v; a[r1][8] = x

                val r2 = 2 * i + 1
                a[r2][0] = 0.0; a[r2][1] = 0.0; a[r2][2] = 0.0
                a[r2][3] = u; a[r2][4] = v; a[r2][5] = 1.0
                a[r2][6] = -y * u; a[r2][7] = -y * v; a[r2][8] = y
            }

            // Gaussian elimination with partial pivoting
            for (col in 0 until 8) {
                var pivot = col
                var maxVal = abs(a[col][col])
                for (row in col + 1 until 8) {
                    val v = abs(a[row][col])
                    if (v > maxVal) {
                        maxVal = v
                        pivot = row
                    }
                }
                if (maxVal < 1e-8) return null
                if (pivot != col) {
                    val tmp = a[col]
                    a[col] = a[pivot]
                    a[pivot] = tmp
                }
                val div = a[col][col]
                for (c in col..8) a[col][c] /= div
                for (row in 0 until 8) {
                    if (row == col) continue
                    val factor = a[row][col]
                    if (abs(factor) > 1e-12) {
                        for (c in col..8) {
                            a[row][c] -= factor * a[col][c]
                        }
                    }
                }
            }

            return Homography(
                doubleArrayOf(
                    a[0][8], a[1][8], a[2][8],
                    a[3][8], a[4][8], a[5][8],
                    a[6][8], a[7][8], 1.0
                )
            )
        }

        fun isValidQuad(tl: Point2D, tr: Point2D, bl: Point2D, br: Point2D): Boolean {
            if (tr.x <= tl.x + 40f || br.x <= bl.x + 40f) return false
            if (bl.y <= tl.y + 40f || br.y <= tr.y + 40f) return false
            val topW = tr.x - tl.x
            val botW = br.x - bl.x
            val leftH = bl.y - tl.y
            val rightH = br.y - tr.y
            val avgW = (topW + botW) / 2f
            val avgH = (leftH + rightH) / 2f
            if (avgW < 60f || avgH < 80f) return false
            val ratio = avgW / avgH
            return ratio in 0.42f..0.98f
        }
    }
}
