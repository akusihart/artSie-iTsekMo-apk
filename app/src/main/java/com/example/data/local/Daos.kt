package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SchoolClassDao {
    @Query(
        """
        SELECT c.*,
            (SELECT COUNT(*) FROM students s WHERE s.classId = c.id) AS studentCount,
            (SELECT COUNT(*) FROM exams e WHERE e.classId = c.id) AS examCount
        FROM classes c
        ORDER BY c.createdAt DESC
        """
    )
    fun observeClassesWithCounts(): Flow<List<ClassWithCounts>>

    @Query("SELECT * FROM classes WHERE id = :classId")
    fun observeClassById(classId: Long): Flow<SchoolClassEntity?>

    @Query("SELECT * FROM classes WHERE id = :classId")
    suspend fun getClassById(classId: Long): SchoolClassEntity?

    @Query("SELECT * FROM classes ORDER BY createdAt DESC")
    suspend fun getAllClasses(): List<SchoolClassEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schoolClass: SchoolClassEntity): Long

    @Update
    suspend fun update(schoolClass: SchoolClassEntity)

    @Delete
    suspend fun delete(schoolClass: SchoolClassEntity)

    @Query("DELETE FROM classes WHERE id = :classId")
    suspend fun deleteById(classId: Long)

    @Query("DELETE FROM classes")
    suspend fun deleteAll()
}

@Dao
interface StudentDao {
    @Query(
        """
        SELECT * FROM students
        WHERE classId = :classId
        ORDER BY gender DESC, fullName ASC, studentNumber ASC
        """
    )
    fun observeStudentsByClass(classId: Long): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE classId = :classId ORDER BY studentNumber ASC")
    suspend fun getStudentsByClass(classId: Long): List<StudentEntity>

    @Query("SELECT * FROM students WHERE classId = :classId AND studentNumber = :studentNumber LIMIT 1")
    suspend fun findByStudentNumber(classId: Long, studentNumber: String): StudentEntity?

    @Query("SELECT * FROM students WHERE id = :studentId")
    suspend fun getById(studentId: Long): StudentEntity?

    @Query("SELECT * FROM students")
    suspend fun getAll(): List<StudentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(student: StudentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(students: List<StudentEntity>)

    @Update
    suspend fun update(student: StudentEntity)

    @Delete
    suspend fun delete(student: StudentEntity)

    @Query("DELETE FROM students WHERE id = :studentId")
    suspend fun deleteById(studentId: Long)
}

@Dao
interface CompetencyDao {
    @Query("SELECT * FROM competencies WHERE classId = :classId ORDER BY quarter ASC, code ASC")
    fun observeByClass(classId: Long): Flow<List<CompetencyEntity>>

    @Query("SELECT * FROM competencies WHERE classId = :classId ORDER BY quarter ASC, code ASC")
    suspend fun getByClass(classId: Long): List<CompetencyEntity>

    @Query("SELECT * FROM competencies")
    suspend fun getAll(): List<CompetencyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(competency: CompetencyEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CompetencyEntity>)

    @Update
    suspend fun update(competency: CompetencyEntity)

    @Delete
    suspend fun delete(competency: CompetencyEntity)
}

@Dao
interface ExamDao {
    @Query("SELECT * FROM exams WHERE classId = :classId ORDER BY quarter ASC, createdAt DESC")
    fun observeByClass(classId: Long): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams ORDER BY createdAt DESC")
    fun observeAllExams(): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE id = :examId")
    fun observeById(examId: Long): Flow<ExamEntity?>

    @Query("SELECT * FROM exams WHERE id = :examId")
    suspend fun getById(examId: Long): ExamEntity?

    @Query("SELECT * FROM exams")
    suspend fun getAll(): List<ExamEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(exam: ExamEntity): Long

    @Update
    suspend fun update(exam: ExamEntity)

    @Delete
    suspend fun delete(exam: ExamEntity)

    @Query("DELETE FROM exams WHERE id = :examId")
    suspend fun deleteById(examId: Long)
}

@Dao
interface ExamItemDao {
    @Query("SELECT * FROM exam_items WHERE examId = :examId ORDER BY itemNumber ASC")
    fun observeByExam(examId: Long): Flow<List<ExamItemEntity>>

    @Query("SELECT * FROM exam_items WHERE examId = :examId ORDER BY itemNumber ASC")
    suspend fun getByExam(examId: Long): List<ExamItemEntity>

    @Query("SELECT * FROM exam_items")
    suspend fun getAll(): List<ExamItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ExamItemEntity>)

    @Query("DELETE FROM exam_items WHERE examId = :examId")
    suspend fun deleteByExam(examId: Long)

    @Transaction
    suspend fun replaceExamItems(examId: Long, items: List<ExamItemEntity>) {
        deleteByExam(examId)
        insertAll(items)
    }
}

@Dao
interface ScanResultDao {
    @Query("SELECT * FROM scan_results WHERE examId = :examId ORDER BY scannedAt DESC")
    fun observeByExam(examId: Long): Flow<List<ScanResultEntity>>

    @Query("SELECT * FROM scan_results WHERE examId = :examId ORDER BY scannedAt DESC")
    suspend fun getByExam(examId: Long): List<ScanResultEntity>

    @Query("SELECT * FROM scan_results WHERE id = :scanId")
    fun observeById(scanId: Long): Flow<ScanResultEntity?>

    @Query("SELECT * FROM scan_results WHERE id = :scanId")
    suspend fun getById(scanId: Long): ScanResultEntity?

    @Query(
        """
        SELECT * FROM scan_results
        WHERE examId = :examId AND studentNumberSnapshot = :studentNumber
        ORDER BY scannedAt DESC
        LIMIT 1
        """
    )
    suspend fun findExistingScan(examId: Long, studentNumber: String): ScanResultEntity?

    @Query("SELECT * FROM scan_results")
    suspend fun getAll(): List<ScanResultEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(scanResult: ScanResultEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(results: List<ScanResultEntity>)

    @Update
    suspend fun update(scanResult: ScanResultEntity)

    @Delete
    suspend fun delete(scanResult: ScanResultEntity)

    @Query("DELETE FROM scan_results WHERE id = :scanId")
    suspend fun deleteById(scanId: Long)
}

@Dao
interface GradeActivityDao {
    @Query(
        """
        SELECT * FROM grade_activities
        WHERE classId = :classId AND quarter = :quarter
        ORDER BY componentType ASC, dateMillis ASC
        """
    )
    fun observeByClassQuarter(classId: Long, quarter: Int): Flow<List<GradeActivityEntity>>

    @Query("SELECT * FROM grade_activities WHERE classId = :classId ORDER BY quarter ASC, dateMillis ASC")
    fun observeAllByClass(classId: Long): Flow<List<GradeActivityEntity>>

    @Query("SELECT * FROM grade_activities WHERE classId = :classId")
    suspend fun getByClass(classId: Long): List<GradeActivityEntity>

    @Query("SELECT * FROM grade_activities WHERE linkedExamId = :examId LIMIT 1")
    suspend fun findByLinkedExam(examId: Long): GradeActivityEntity?

    @Query("SELECT * FROM grade_activities")
    suspend fun getAll(): List<GradeActivityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(activity: GradeActivityEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(activities: List<GradeActivityEntity>)

    @Update
    suspend fun update(activity: GradeActivityEntity)

    @Delete
    suspend fun delete(activity: GradeActivityEntity)
}

@Dao
interface ActivityScoreDao {
    @Query(
        """
        SELECT s.* FROM activity_scores s
        INNER JOIN grade_activities a ON s.activityId = a.id
        WHERE a.classId = :classId
        """
    )
    fun observeScoresByClass(classId: Long): Flow<List<ActivityScoreEntity>>

    @Query(
        """
        SELECT s.* FROM activity_scores s
        INNER JOIN grade_activities a ON s.activityId = a.id
        WHERE a.classId = :classId
        """
    )
    suspend fun getScoresByClass(classId: Long): List<ActivityScoreEntity>

    @Query("SELECT * FROM activity_scores")
    suspend fun getAll(): List<ActivityScoreEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(score: ActivityScoreEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(scores: List<ActivityScoreEntity>)

    @Query("DELETE FROM activity_scores WHERE activityId = :activityId AND studentId = :studentId")
    suspend fun deleteScore(activityId: Long, studentId: Long)
}
