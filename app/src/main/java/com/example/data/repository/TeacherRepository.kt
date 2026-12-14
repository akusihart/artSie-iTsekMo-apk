package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.*
import com.example.domain.grading.ExamScoringEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json

class TeacherRepository(
    private val db: TeacherDatabase
) {
    private val classDao = db.schoolClassDao()
    private val studentDao = db.studentDao()
    private val competencyDao = db.competencyDao()
    private val examDao = db.examDao()
    private val examItemDao = db.examItemDao()
    private val scanDao = db.scanResultDao()
    private val activityDao = db.gradeActivityDao()
    private val scoreDao = db.activityScoreDao()

    private val backupJson = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    // Classes
    fun observeClassesWithCounts(): Flow<List<ClassWithCounts>> = classDao.observeClassesWithCounts()
    fun observeClassById(classId: Long): Flow<SchoolClassEntity?> = classDao.observeClassById(classId)
    suspend fun getClassById(classId: Long): SchoolClassEntity? = classDao.getClassById(classId)
    suspend fun saveClass(schoolClass: SchoolClassEntity): Long =
        if (schoolClass.id == 0L) classDao.insert(schoolClass)
        else {
            classDao.update(schoolClass)
            schoolClass.id
        }

    suspend fun deleteClass(classId: Long) = classDao.deleteById(classId)

    // Students
    fun observeStudents(classId: Long): Flow<List<StudentEntity>> = studentDao.observeStudentsByClass(classId)
    suspend fun getStudents(classId: Long): List<StudentEntity> = studentDao.getStudentsByClass(classId)
    suspend fun findStudentByNumber(classId: Long, studentNumber: String): StudentEntity? =
        studentDao.findByStudentNumber(classId, studentNumber)
    suspend fun getStudentById(studentId: Long): StudentEntity? = studentDao.getById(studentId)

    suspend fun saveStudent(student: StudentEntity): Long =
        if (student.id == 0L) studentDao.insert(student)
        else {
            studentDao.update(student)
            student.id
        }

    suspend fun importStudents(classId: Long, imported: List<StudentEntity>): Int {
        if (imported.isEmpty()) return 0
        val normalized = imported.mapIndexed { idx, s ->
            s.copy(
                id = 0,
                classId = classId,
                studentNumber = s.studentNumber.ifBlank { "%03d".format(idx + 1) }
            )
        }
        studentDao.insertAll(normalized)
        return normalized.size
    }

    suspend fun deleteStudent(studentId: Long) = studentDao.deleteById(studentId)

    // Competencies
    fun observeCompetencies(classId: Long): Flow<List<CompetencyEntity>> = competencyDao.observeByClass(classId)
    suspend fun getCompetencies(classId: Long): List<CompetencyEntity> = competencyDao.getByClass(classId)
    suspend fun saveCompetency(competency: CompetencyEntity): Long =
        if (competency.id == 0L) competencyDao.insert(competency)
        else {
            competencyDao.update(competency)
            competency.id
        }
    suspend fun deleteCompetency(competency: CompetencyEntity) = competencyDao.delete(competency)

    // Exams & Items
    fun observeExamsByClass(classId: Long): Flow<List<ExamEntity>> = examDao.observeByClass(classId)
    fun observeAllExams(): Flow<List<ExamEntity>> = examDao.observeAllExams()
    fun observeExam(examId: Long): Flow<ExamEntity?> = examDao.observeById(examId)
    suspend fun getExam(examId: Long): ExamEntity? = examDao.getById(examId)
    fun observeExamItems(examId: Long): Flow<List<ExamItemEntity>> = examItemDao.observeByExam(examId)
    suspend fun getExamItems(examId: Long): List<ExamItemEntity> = examItemDao.getByExam(examId)

    suspend fun saveExamWithItems(exam: ExamEntity, items: List<ExamItemEntity>): Long {
        return db.withTransaction {
            val examId = if (exam.id == 0L) {
                examDao.insert(exam)
            } else {
                examDao.update(exam)
                exam.id
            }
            val boundItems = items.map { it.copy(id = 0, examId = examId) }
            examItemDao.replaceExamItems(examId, boundItems)

            // Sync linked grade activity if componentType != NONE
            if (exam.componentType in listOf("WW", "PT", "QA")) {
                val hps = boundItems.sumOf { it.points }
                val existingAct = activityDao.findByLinkedExam(examId)
                if (existingAct == null) {
                    activityDao.insert(
                        GradeActivityEntity(
                            classId = exam.classId,
                            quarter = exam.quarter,
                            componentType = exam.componentType,
                            title = exam.title,
                            maxScore = hps,
                            linkedExamId = examId
                        )
                    )
                } else {
                    activityDao.update(
                        existingAct.copy(
                            quarter = exam.quarter,
                            componentType = exam.componentType,
                            title = exam.title,
                            maxScore = hps
                        )
                    )
                }
            }
            examId
        }
    }

    suspend fun deleteExam(examId: Long) = examDao.deleteById(examId)

    // Scan Results
    fun observeScansByExam(examId: Long): Flow<List<ScanResultEntity>> = scanDao.observeByExam(examId)
    suspend fun getScansByExam(examId: Long): List<ScanResultEntity> = scanDao.getByExam(examId)
    fun observeScanById(scanId: Long): Flow<ScanResultEntity?> = scanDao.observeById(scanId)
    suspend fun getScanById(scanId: Long): ScanResultEntity? = scanDao.getById(scanId)
    suspend fun findExistingScan(examId: Long, studentNumber: String): ScanResultEntity? =
        scanDao.findExistingScan(examId, studentNumber)

    suspend fun saveScanResultAndSyncClassRecord(
        scan: ScanResultEntity,
        replaceExistingId: Long? = null
    ): Long {
        return db.withTransaction {
            val finalScan = if (replaceExistingId != null) {
                scan.copy(id = replaceExistingId)
            } else scan
            val savedId = if (finalScan.id == 0L) {
                scanDao.insert(finalScan)
            } else {
                scanDao.update(finalScan)
                finalScan.id
            }

            // Sync score into linked GradeActivityEntity if student is matched
            val studentId = finalScan.studentId
            if (studentId != null) {
                val linkedAct = activityDao.findByLinkedExam(finalScan.examId)
                if (linkedAct != null) {
                    scoreDao.upsert(
                        ActivityScoreEntity(
                            activityId = linkedAct.id,
                            studentId = studentId,
                            score = finalScan.totalScore
                        )
                    )
                }
            }
            savedId
        }
    }

    suspend fun updateScanAnswersAndRegrade(
        scanId: Long,
        updatedAnswers: List<ScannedItemAnswer>
    ) {
        val existing = scanDao.getById(scanId) ?: return
        val exam = examDao.getById(existing.examId) ?: return
        val items = examItemDao.getByExam(exam.id)
        val comps = competencyDao.getByClass(exam.classId).associateBy { it.id }
        val calc = ExamScoringEngine.gradeStudentAnswers(exam, items, updatedAnswers, comps)
        val updated = existing.copy(
            rawAnswersJson = ExamScoringEngine.encodeRawAnswers(updatedAnswers),
            totalScore = calc.totalScore,
            highestPossibleScore = calc.highestPossibleScore,
            percentage = calc.percentage,
            passed = calc.passed
        )
        saveScanResultAndSyncClassRecord(updated)
    }

    suspend fun deleteScan(scanId: Long) = scanDao.deleteById(scanId)

    // Gradebook Activities & Scores
    fun observeActivities(classId: Long): Flow<List<GradeActivityEntity>> = activityDao.observeAllByClass(classId)
    fun observeScores(classId: Long): Flow<List<ActivityScoreEntity>> = scoreDao.observeScoresByClass(classId)
    suspend fun getActivities(classId: Long): List<GradeActivityEntity> = activityDao.getByClass(classId)
    suspend fun getScores(classId: Long): List<ActivityScoreEntity> = scoreDao.getScoresByClass(classId)

    suspend fun saveActivity(activity: GradeActivityEntity): Long =
        if (activity.id == 0L) activityDao.insert(activity)
        else {
            activityDao.update(activity)
            activity.id
        }

    suspend fun deleteActivity(activity: GradeActivityEntity) = activityDao.delete(activity)

    suspend fun setActivityScore(activityId: Long, studentId: Long, score: Double?) {
        if (score == null) {
            scoreDao.deleteScore(activityId, studentId)
        } else {
            scoreDao.upsert(ActivityScoreEntity(activityId = activityId, studentId = studentId, score = score))
        }
    }

    // Backup & Restore / Clear Data
    suspend fun exportFullBackupJson(settings: AppSettings? = null): String {
        val payload = FullBackupPayload(
            teacherName = settings?.teacherName.orEmpty(),
            schoolName = settings?.schoolName.orEmpty(),
            schoolId = settings?.schoolId.orEmpty(),
            division = settings?.division.orEmpty(),
            region = settings?.region.orEmpty(),
            defaultPassingPercent = settings?.defaultPassingPercent ?: 75,
            themePreset = settings?.themePreset,
            customBgHex = settings?.customBgHex?.ifBlank { null },
            customCardHex = settings?.customCardHex?.ifBlank { null },
            customTextHex = settings?.customTextHex?.ifBlank { null },
            customAccentHex = settings?.customAccentHex?.ifBlank { null },
            customTealHex = settings?.customTealHex?.ifBlank { null },
            classes = classDao.getAllClasses(),
            students = studentDao.getAll(),
            competencies = competencyDao.getAll(),
            exams = examDao.getAll(),
            examItems = examItemDao.getAll(),
            scanResults = scanDao.getAll(),
            gradeActivities = activityDao.getAll(),
            activityScores = scoreDao.getAll()
        )
        return backupJson.encodeToString(payload)
    }

    suspend fun restoreFullBackupJson(rawJson: String): FullBackupPayload {
        val payload = backupJson.decodeFromString<FullBackupPayload>(rawJson)
        db.withTransaction {
            classDao.deleteAll()
            payload.classes.forEach { classDao.insert(it) }
            if (payload.students.isNotEmpty()) studentDao.insertAll(payload.students)
            if (payload.competencies.isNotEmpty()) competencyDao.insertAll(payload.competencies)
            payload.exams.forEach { examDao.insert(it) }
            if (payload.examItems.isNotEmpty()) examItemDao.insertAll(payload.examItems)
            if (payload.scanResults.isNotEmpty()) scanDao.insertAll(payload.scanResults)
            if (payload.gradeActivities.isNotEmpty()) activityDao.insertAll(payload.gradeActivities)
            if (payload.activityScores.isNotEmpty()) scoreDao.insertAll(payload.activityScores)
        }
        return payload
    }

    suspend fun clearAllData() {
        db.withTransaction {
            classDao.deleteAll()
        }
    }

    /**
     * Optional sample Filipino DepEd class & exam so teachers can immediately test
     * OMR printing, CameraX scanning, and e-Class Record if they tap "Halimbawang Klase".
     */
    suspend fun seedSampleDepEdClass(): Long {
        return db.withTransaction {
            val classId = classDao.insert(
                SchoolClassEntity(
                    name = "Grade 7 - Sampaguita",
                    subject = "Mathematics 7",
                    gradeLevel = "Grade 7",
                    section = "Sampaguita",
                    schoolYear = "2026-2027",
                    gradingPreset = "SCIENCE_MATH",
                    wwWeight = 40.0,
                    ptWeight = 40.0,
                    qaWeight = 20.0,
                    useTransmutation = true
                )
            )
            val students = listOf(
                StudentEntity(classId = classId, studentNumber = "001", lrn = "109845120001", fullName = "Bautista, Miguel A.", gender = "M"),
                StudentEntity(classId = classId, studentNumber = "002", lrn = "109845120002", fullName = "Dela Cruz, Juan P.", gender = "M"),
                StudentEntity(classId = classId, studentNumber = "003", lrn = "109845120003", fullName = "Mendoza, Carlo R.", gender = "M"),
                StudentEntity(classId = classId, studentNumber = "004", lrn = "109845120004", fullName = "Reyes, Maria Clara S.", gender = "F"),
                StudentEntity(classId = classId, studentNumber = "005", lrn = "109845120005", fullName = "Santos, Angela L.", gender = "F")
            )
            studentDao.insertAll(students)
            val savedStudents = studentDao.getStudentsByClass(classId)

            val c1 = competencyDao.insert(
                CompetencyEntity(classId = classId, code = "M7NS-Ia-1", description = "Illustrates well-defined sets, subsets, universal sets", quarter = 1)
            )
            val c2 = competencyDao.insert(
                CompetencyEntity(classId = classId, code = "M7NS-Ib-1", description = "Solves problems involving sets with Venn Diagrams", quarter = 1)
            )

            val examId = examDao.insert(
                ExamEntity(
                    classId = classId,
                    title = "Unang Markahang Pagsusulit",
                    quarter = 1,
                    componentType = "QA",
                    itemCount = 20,
                    optionType = "MC_4",
                    defaultPoints = 1.0,
                    passingPercent = 75.0
                )
            )
            val keys = listOf("A", "B", "C", "D", "A", "C", "B", "D", "A", "B", "C", "D", "A", "B", "C", "D", "A", "B", "C", "D")
            val items = keys.mapIndexed { idx, ans ->
                ExamItemEntity(
                    examId = examId,
                    itemNumber = idx + 1,
                    questionType = "MC",
                    correctAnswers = ans,
                    points = 1.0,
                    competencyId = if (idx < 10) c1 else c2
                )
            }
            examItemDao.insertAll(items)

            val wwAct = activityDao.insert(
                GradeActivityEntity(classId = classId, quarter = 1, componentType = "WW", title = "Quiz 1: Sets", maxScore = 20.0)
            )
            val ptAct = activityDao.insert(
                GradeActivityEntity(classId = classId, quarter = 1, componentType = "PT", title = "Venn Diagram Output", maxScore = 30.0)
            )
            val qaAct = activityDao.insert(
                GradeActivityEntity(classId = classId, quarter = 1, componentType = "QA", title = "Unang Markahang Pagsusulit", maxScore = 20.0, linkedExamId = examId)
            )

            val sampleScores = listOf(18.0 to 27.0, 15.0 to 24.0, 19.0 to 29.0, 17.0 to 28.0, 14.0 to 22.0)
            savedStudents.forEachIndexed { idx, st ->
                val (ww, pt) = sampleScores.getOrElse(idx) { 15.0 to 25.0 }
                scoreDao.upsert(ActivityScoreEntity(activityId = wwAct, studentId = st.id, score = ww))
                scoreDao.upsert(ActivityScoreEntity(activityId = ptAct, studentId = st.id, score = pt))
                val qaScore = (14 + idx).coerceAtMost(20).toDouble()
                scoreDao.upsert(ActivityScoreEntity(activityId = qaAct, studentId = st.id, score = qaScore))
            }
            classId
        }
    }
}
