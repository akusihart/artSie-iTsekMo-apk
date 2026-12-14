package com.example

import com.example.data.local.*
import com.example.domain.grading.DepEdGrading
import com.example.domain.grading.ExamScoringEngine
import com.example.omr.Homography
import com.example.omr.OmrSheetSpec
import com.example.omr.Point2D
import com.example.ui.theme.ThemePreset
import com.example.ui.theme.toHexRgb
import org.junit.Assert.*
import org.junit.Test

class TeacherAppCoreTests {

    @Test
    fun depedTransmutation_matchesOfficialBands() {
        assertEquals(100, DepEdGrading.transmute(100.0))
        assertEquals(99, DepEdGrading.transmute(98.40))
        assertEquals(90, DepEdGrading.transmute(84.50))
        assertEquals(75, DepEdGrading.transmute(60.00))
        assertEquals(75, DepEdGrading.transmute(61.59))
        assertEquals(74, DepEdGrading.transmute(59.99))
        assertEquals(60, DepEdGrading.transmute(2.50))
    }

    @Test
    fun depedQuarterGrades_treatsMissingScoresAsZero_andMarksProvisional() {
        val cls = SchoolClassEntity(
            id = 1L,
            name = "G7 Sampaguita",
            subject = "Math 7",
            gradeLevel = "Grade 7",
            section = "Sampaguita",
            wwWeight = 40.0,
            ptWeight = 40.0,
            qaWeight = 20.0,
            useTransmutation = true
        )
        val stu = StudentEntity(id = 10L, classId = 1L, studentNumber = "001", fullName = "Juan Dela Cruz")
        val acts = listOf(
            GradeActivityEntity(id = 1L, classId = 1L, quarter = 1, componentType = "WW", title = "Q1", maxScore = 20.0),
            GradeActivityEntity(id = 2L, classId = 1L, quarter = 1, componentType = "PT", title = "P1", maxScore = 50.0)
            // No QA yet -> provisional ("Pansamantala")
        )
        val scores = listOf(
            ActivityScoreEntity(activityId = 1L, studentId = 10L, score = 16.0),
            ActivityScoreEntity(activityId = 2L, studentId = 10L, score = 45.0)
        )
        val result = DepEdGrading.computeQuarterGrades(cls, 1, listOf(stu), acts, scores).first()
        assertTrue(result.isProvisional)
        // WW: 16/20 = 80% * 0.4 = 32; PT: 45/50 = 90% * 0.4 = 36; QA: 0 -> Initial = 68.0
        assertEquals(68.0, result.initialGrade, 0.01)
        assertEquals(80, result.termGrade)
    }

    @Test
    fun answerKeyParser_handlesInlineMultiAndBonusAndColumnPaste() {
        val inline = ExamScoringEngine.parseAnswerKeyInput("1.A 2.B 3.A,C 4.*", itemCount = 5, isMixedTf = false)
        assertEquals("A", inline[1])
        assertEquals("B", inline[2])
        assertEquals("A,C", inline[3])
        assertEquals("*", inline[4])

        val colPaste = ExamScoringEngine.parseAnswerKeyInput("T\nF\nC\n*", itemCount = 4, isMixedTf = true)
        assertEquals("A", colPaste[1])
        assertEquals("B", colPaste[2])
        assertEquals("C", colPaste[3])
        assertEquals("*", colPaste[4])
    }

    @Test
    fun examScoring_supportsBonusAndMultiAnswerAndPassing() {
        val exam = ExamEntity(id = 1L, classId = 1L, title = "Quiz", itemCount = 4, passingPercent = 75.0)
        val items = listOf(
            ExamItemEntity(examId = 1L, itemNumber = 1, correctAnswers = "A", points = 1.0),
            ExamItemEntity(examId = 1L, itemNumber = 2, correctAnswers = "B,D", points = 2.0),
            ExamItemEntity(examId = 1L, itemNumber = 3, correctAnswers = "*", points = 1.0),
            ExamItemEntity(examId = 1L, itemNumber = 4, correctAnswers = "C", points = 1.0)
        )
        val answers = listOf(
            ScannedItemAnswer(1, listOf("A")),
            ScannedItemAnswer(2, listOf("D")), // matches one of B,D
            ScannedItemAnswer(3, emptyList()), // bonus still awards 1.0
            ScannedItemAnswer(4, listOf("A"))  // wrong
        )
        val calc = ExamScoringEngine.gradeStudentAnswers(exam, items, answers)
        assertEquals(4.0, calc.totalScore, 0.01)
        assertEquals(5.0, calc.highestPossibleScore, 0.01)
        assertEquals(80.0, calc.percentage, 0.01)
        assertTrue(calc.passed)
    }

    @Test
    fun omrStripEncodingAndHomography_roundTripAccurately() {
        val bits = OmrSheetSpec.encodeStripBits(examId = 42L, studentCode = 19, pageNumber = 2)
        val decoded = OmrSheetSpec.decodeStripBits(bits)
        assertNotNull(decoded)
        assertTrue(decoded!!.isChecksumValid)
        assertEquals(42, decoded.examIdLow12)
        assertEquals(19, decoded.studentCode)
        assertEquals(2, decoded.pageNumber)

        val h = Homography.fromUnitSquareToQuad(
            tl = Point2D(100f, 100f),
            tr = Point2D(500f, 110f),
            bl = Point2D(90f, 700f),
            br = Point2D(510f, 690f)
        )
        assertNotNull(h)
        val mid = h!!.map(0.5f, 0.5f)
        assertTrue(mid.x in 280f..320f)
        assertTrue(mid.y in 380f..420f)
    }

    @Test
    fun omrProcessor_detectsSyntheticPrintedSheetAndReadsShadedBubbles() {
        // Render a crisp 595x842 grayscale frame matching OmrSheetSpec geometry
        val w = 595
        val h = 842
        val luma = ByteArray(w * h) { 248.toByte() } // bright paper white

        fun fillRect(x0: Float, y0: Float, x1: Float, y1: Float, value: Int) {
            val ix0 = x0.toInt().coerceIn(0, w - 1)
            val iy0 = y0.toInt().coerceIn(0, h - 1)
            val ix1 = x1.toInt().coerceIn(0, w - 1)
            val iy1 = y1.toInt().coerceIn(0, h - 1)
            for (y in iy0..iy1) {
                for (x in ix0..ix1) {
                    luma[y * w + x] = value.toByte()
                }
            }
        }

        fun fillCircle(cx: Float, cy: Float, r: Float, value: Int) {
            val ix0 = (cx - r).toInt().coerceIn(0, w - 1)
            val iy0 = (cy - r).toInt().coerceIn(0, h - 1)
            val ix1 = (cx + r).toInt().coerceIn(0, w - 1)
            val iy1 = (cy + r).toInt().coerceIn(0, h - 1)
            for (y in iy0..iy1) {
                for (x in ix0..ix1) {
                    val dx = x - cx
                    val dy = y - cy
                    if (dx * dx + dy * dy <= r * r) {
                        luma[y * w + x] = value.toByte()
                    }
                }
            }
        }

        // 1. Draw 4 corner bullseyes
        val corners = listOf(
            OmrSheetSpec.FRAME_LEFT to OmrSheetSpec.FRAME_TOP,
            OmrSheetSpec.FRAME_RIGHT to OmrSheetSpec.FRAME_TOP,
            OmrSheetSpec.FRAME_LEFT to OmrSheetSpec.FRAME_BOTTOM,
            OmrSheetSpec.FRAME_RIGHT to OmrSheetSpec.FRAME_BOTTOM
        )
        for ((cx, cy) in corners) {
            fillRect(cx - 12f, cy - 12f, cx + 12f, cy + 12f, 15)
            fillRect(cx - 7f, cy - 7f, cx + 7f, cy + 7f, 248)
            fillRect(cx - 3.5f, cy - 3.5f, cx + 3.5f, cy + 3.5f, 15)
        }

        fun toPtX(u: Float) = OmrSheetSpec.FRAME_LEFT + u * OmrSheetSpec.FRAME_WIDTH
        fun toPtY(v: Float) = OmrSheetSpec.FRAME_TOP + v * OmrSheetSpec.FRAME_HEIGHT

        // 2. Draw binary metadata strip for examId=7, studentCode=3, page=1
        val bits = OmrSheetSpec.encodeStripBits(examId = 7L, studentCode = 3, pageNumber = 1)
        val cellW = (OmrSheetSpec.BARCODE_END_U - OmrSheetSpec.BARCODE_START_U) * OmrSheetSpec.FRAME_WIDTH / OmrSheetSpec.BARCODE_CELL_COUNT
        val stripY = toPtY(OmrSheetSpec.BARCODE_CENTER_V)
        for (i in bits.indices) {
            if (bits[i]) {
                val cx = toPtX(OmrSheetSpec.barcodeCellU(i))
                fillRect(cx - cellW * 0.42f, stripY - 5.5f, cx + cellW * 0.42f, stripY + 5.5f, 15)
            }
        }

        // 3. Shade expected answers for a 5-item exam: 1=A, 2=C, 3=B, 4=D, 5=A
        val expected = listOf(0, 2, 1, 3, 0)
        expected.forEachIndexed { idx, optIdx ->
            val (bu, bv) = OmrSheetSpec.itemPosition(idx, optIdx)
            fillCircle(toPtX(bu), toPtY(bv), OmrSheetSpec.BUBBLE_RADIUS_PT, 25)
        }

        val exam = ExamEntity(id = 7L, classId = 1L, title = "Test", itemCount = 5, optionType = "MC_4")
        val items = (1..5).map { ExamItemEntity(examId = 7L, itemNumber = it, correctAnswers = "A") }
        val frame = com.example.omr.GrayFrame(w, h, luma)

        val scanOut = com.example.omr.OmrProcessor.processFrame(frame, exam, items)
        val strip = scanOut?.decodedStrip
        assertNotNull(strip)
        assertEquals(7, strip!!.examIdLow12)
        assertEquals(3, strip.studentCode)
        assertEquals(1, scanOut.pageNumber)
        assertEquals(listOf("A"), scanOut.answers[0].selectedOptions)
        assertEquals(listOf("C"), scanOut.answers[1].selectedOptions)
        assertEquals(listOf("B"), scanOut.answers[2].selectedOptions)
        assertEquals(listOf("D"), scanOut.answers[3].selectedOptions)
        assertEquals(listOf("A"), scanOut.answers[4].selectedOptions)
    }

    @Test
    fun customThemePalette_resolvesAndPreservesCustomColors() {
        val settings = AppSettings(
            themePreset = ThemePreset.CUSTOM.palette.key,
            customBgHex = "#FAF8F3",
            customCardHex = "#FFFFFF",
            customTextHex = "#1A2220",
            customAccentHex = "#FB7185",
            customTealHex = "#2DD4BF"
        )
        val palette = settings.resolvePalette()
        assertEquals("CUSTOM", palette.key)
        assertFalse(palette.isDark)
        assertEquals("#FAF8F3", palette.bg.toHexRgb())
        assertEquals("#FB7185", palette.accent.toHexRgb())
        assertEquals("#2DD4BF", palette.teal.toHexRgb())

        // Switching to another preset uses that preset while keeping custom hex values intact
        val switched = settings.copy(themePreset = ThemePreset.ROSE.palette.key)
        assertEquals("ROSE", switched.resolvePalette().key)
        assertEquals("#FB7185", switched.customAccentHex)
    }

    @Test
    fun backupPayload_decodesOlderBackupsWithoutThemeFields() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val legacyJson = """{"version":1,"exportedAt":123,"teacherName":"Guro A","classes":[]}"""
        val payload = json.decodeFromString(FullBackupPayload.serializer(), legacyJson)
        assertEquals("Guro A", payload.teacherName)
        assertNull(payload.themePreset)
        assertNull(payload.customAccentHex)
    }

    @Test
    fun appLinks_matchConfiguredGithubReleaseUrls() {
        assertEquals(
            "https://github.com/akusihart/artSie-iTsekMo-apk/releases/latest",
            com.example.export.PrintAndShareHelper.APP_LATEST_RELEASE_URL
        )
    }
}
