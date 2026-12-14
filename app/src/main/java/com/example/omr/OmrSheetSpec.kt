package com.example.omr

/**
 * Shared normalized coordinate geometry for A4 OMR Bubble Sheets.
 * All (u, v) coordinates are normalized [0.0 .. 1.0] relative to the 4 corner
 * fiducial marker centers so the PDF generator and CameraX homography OMR reader
 * align deterministically.
 */
object OmrSheetSpec {
    // A4 dimensions in PostScript points (72 DPI)
    const val A4_WIDTH_PT = 595f
    const val A4_HEIGHT_PT = 842f

    // Corner fiducial center coordinates in A4 points
    const val CORNER_MARGIN_PT = 40f
    const val FRAME_LEFT = CORNER_MARGIN_PT
    const val FRAME_TOP = CORNER_MARGIN_PT
    const val FRAME_RIGHT = A4_WIDTH_PT - CORNER_MARGIN_PT
    const val FRAME_BOTTOM = A4_HEIGHT_PT - CORNER_MARGIN_PT
    const val FRAME_WIDTH = FRAME_RIGHT - FRAME_LEFT   // 515f
    const val FRAME_HEIGHT = FRAME_BOTTOM - FRAME_TOP // 762f
    const val EXPECTED_ASPECT_RATIO = FRAME_WIDTH / FRAME_HEIGHT // ~0.67585f

    const val ITEMS_PER_PAGE = 50
    const val ROWS_PER_COLUMN = 25
    const val COLUMNS_PER_PAGE = 2

    // Calibration + binary metadata strip (32 cells total)
    const val BARCODE_CELL_COUNT = 32
    const val BARCODE_START_U = 0.08f
    const val BARCODE_END_U = 0.92f
    const val BARCODE_CENTER_V = 0.155f

    // Bubble grid normalized coordinates
    const val GRID_TOP_V = 0.228f
    const val ROW_PITCH_V = 0.0298f
    const val COL0_LABEL_U = 0.065f
    const val COL1_LABEL_U = 0.545f
    const val COL0_FIRST_OPTION_U = 0.145f
    const val COL1_FIRST_OPTION_U = 0.625f
    const val OPTION_PITCH_U = 0.066f
    const val BUBBLE_RADIUS_PT = 6.2f

    val OPTION_LETTERS_4 = listOf("A", "B", "C", "D")
    val OPTION_LETTERS_5 = listOf("A", "B", "C", "D", "E")
    val OPTION_LETTERS_TF = listOf("A", "B") // A = Tama (True), B = Mali (False)

    fun pageCountFor(itemCount: Int): Int =
        ((itemCount - 1).coerceAtLeast(0) / ITEMS_PER_PAGE) + 1

    fun itemPosition(indexOnPage: Int, optionIndex: Int): Pair<Float, Float> {
        val col = indexOnPage / ROWS_PER_COLUMN
        val row = indexOnPage % ROWS_PER_COLUMN
        val firstOptU = if (col == 0) COL0_FIRST_OPTION_U else COL1_FIRST_OPTION_U
        val u = firstOptU + optionIndex * OPTION_PITCH_U
        val v = GRID_TOP_V + row * ROW_PITCH_V
        return u to v
    }

    fun labelPosition(indexOnPage: Int): Pair<Float, Float> {
        val col = indexOnPage / ROWS_PER_COLUMN
        val row = indexOnPage % ROWS_PER_COLUMN
        val u = if (col == 0) COL0_LABEL_U else COL1_LABEL_U
        val v = GRID_TOP_V + row * ROW_PITCH_V
        return u to v
    }

    fun barcodeCellU(cellIndex: Int): Float {
        val step = (BARCODE_END_U - BARCODE_START_U) / BARCODE_CELL_COUNT
        return BARCODE_START_U + (cellIndex + 0.5f) * step
    }

    /**
     * Encodes examId (12-bit), studentCode (10-bit: 0=blank, else studentId mod 1023 + 1),
     * pageNumber (3-bit), and checksum (3-bit) into 32 boolean cells:
     * [0]=true(black ref), [1]=false(white ref), [2..29]=28 payload bits, [30]=false, [31]=true
     */
    fun encodeStripBits(examId: Long, studentCode: Int, pageNumber: Int): BooleanArray {
        val bits = BooleanArray(BARCODE_CELL_COUNT)
        bits[0] = true
        bits[1] = false
        bits[30] = false
        bits[31] = true

        val examBits = (examId and 0xFFFL).toInt()
        val stuBits = studentCode.coerceIn(0, 1023)
        val pageBits = pageNumber.coerceIn(1, 7)
        val checksum = (examBits + stuBits + pageBits) and 0x7

        var cursor = 2
        for (b in 0 until 12) {
            bits[cursor++] = ((examBits shr b) and 1) == 1
        }
        for (b in 0 until 10) {
            bits[cursor++] = ((stuBits shr b) and 1) == 1
        }
        for (b in 0 until 3) {
            bits[cursor++] = ((pageBits shr b) and 1) == 1
        }
        for (b in 0 until 3) {
            bits[cursor++] = ((checksum shr b) and 1) == 1
        }
        return bits
    }

    data class DecodedStrip(
        val examIdLow12: Int,
        val studentCode: Int,
        val pageNumber: Int,
        val isChecksumValid: Boolean
    )

    fun decodeStripBits(bits: BooleanArray): DecodedStrip? {
        if (bits.size != BARCODE_CELL_COUNT) return null
        // Verify reference anchors
        if (!bits[0] || bits[1] || bits[30] || !bits[31]) return null

        var cursor = 2
        var examBits = 0
        for (b in 0 until 12) {
            if (bits[cursor++]) examBits = examBits or (1 shl b)
        }
        var stuBits = 0
        for (b in 0 until 10) {
            if (bits[cursor++]) stuBits = stuBits or (1 shl b)
        }
        var pageBits = 0
        for (b in 0 until 3) {
            if (bits[cursor++]) pageBits = pageBits or (1 shl b)
        }
        var checksum = 0
        for (b in 0 until 3) {
            if (bits[cursor++]) checksum = checksum or (1 shl b)
        }
        val expected = (examBits + stuBits + pageBits) and 0x7
        return DecodedStrip(
            examIdLow12 = examBits,
            studentCode = stuBits,
            pageNumber = pageBits.coerceAtLeast(1),
            isChecksumValid = (checksum == expected)
        )
    }

    fun studentCodeFor(studentId: Long?): Int {
        if (studentId == null || studentId <= 0L) return 0
        return ((studentId - 1) % 1023 + 1).toInt()
    }
}
