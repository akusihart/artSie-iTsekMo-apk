package com.example.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Immutable
@Serializable
@Entity(tableName = "classes")
data class SchoolClassEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val subject: String,
    val gradeLevel: String,
    val section: String,
    val schoolYear: String = "2026-2027",
    val gradingPreset: String = "LANGUAGES", // LANGUAGES, SCIENCE_MATH, MAPEH_TLE, SHS_CORE, CUSTOM
    val wwWeight: Double = 30.0,
    val ptWeight: Double = 50.0,
    val qaWeight: Double = 20.0,
    val useTransmutation: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
@Serializable
@Entity(
    tableName = "students",
    foreignKeys = [
        ForeignKey(
            entity = SchoolClassEntity::class,
            parentColumns = ["id"],
            childColumns = ["classId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["classId", "studentNumber"], unique = true),
        Index(value = ["classId"])
    ]
)
data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val classId: Long,
    val studentNumber: String,
    val lrn: String = "",
    val fullName: String,
    val gender: String = "M", // "M" or "F" for DepEd e-Class Record sorting
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
@Serializable
@Entity(
    tableName = "competencies",
    foreignKeys = [
        ForeignKey(
            entity = SchoolClassEntity::class,
            parentColumns = ["id"],
            childColumns = ["classId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["classId"])]
)
data class CompetencyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val classId: Long,
    val code: String,
    val description: String,
    val quarter: Int = 1
)

@Immutable
@Serializable
@Entity(
    tableName = "exams",
    foreignKeys = [
        ForeignKey(
            entity = SchoolClassEntity::class,
            parentColumns = ["id"],
            childColumns = ["classId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["classId"])]
)
data class ExamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val classId: Long,
    val title: String,
    val quarter: Int = 1,
    val componentType: String = "QA", // WW, PT, QA, NONE
    val itemCount: Int,
    val optionType: String = "MC_4", // MC_4, MC_5, MIXED_TF
    val defaultPoints: Double = 1.0,
    val passingPercent: Double = 75.0,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
@Serializable
@Entity(
    tableName = "exam_items",
    foreignKeys = [
        ForeignKey(
            entity = ExamEntity::class,
            parentColumns = ["id"],
            childColumns = ["examId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CompetencyEntity::class,
            parentColumns = ["id"],
            childColumns = ["competencyId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["examId", "itemNumber"], unique = true),
        Index(value = ["competencyId"])
    ]
)
data class ExamItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val examId: Long,
    val itemNumber: Int,
    val questionType: String = "MC", // "MC" or "TF" (T = A, F = B on printed sheet)
    val correctAnswers: String = "A", // e.g. "A", "A,C", or "*" for bonus item
    val points: Double = 1.0,
    val competencyId: Long? = null
)

@Immutable
@Serializable
data class ScannedItemAnswer(
    val itemNumber: Int,
    val selectedOptions: List<String> = emptyList(), // e.g., ["A"] or empty if blank
    val status: String = "OK", // OK, BLANK, MULTIPLE, AMBIGUOUS, OVERRIDDEN
    val confidence: Float = 1f
)

@Immutable
@Serializable
@Entity(
    tableName = "scan_results",
    foreignKeys = [
        ForeignKey(
            entity = ExamEntity::class,
            parentColumns = ["id"],
            childColumns = ["examId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["examId", "studentNumberSnapshot"]),
        Index(value = ["studentId"]),
        Index(value = ["examId"])
    ]
)
data class ScanResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val examId: Long,
    val studentId: Long? = null,
    val studentNumberSnapshot: String = "",
    val studentNameSnapshot: String = "Hindi Nakilala",
    val rawAnswersJson: String = "[]",
    val pagesScanned: String = "1",
    val totalScore: Double = 0.0,
    val highestPossibleScore: Double = 0.0,
    val percentage: Double = 0.0,
    val passed: Boolean = false,
    val scannedAt: Long = System.currentTimeMillis(),
    val notes: String = ""
)

@Immutable
@Serializable
@Entity(
    tableName = "grade_activities",
    foreignKeys = [
        ForeignKey(
            entity = SchoolClassEntity::class,
            parentColumns = ["id"],
            childColumns = ["classId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ExamEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedExamId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["classId", "quarter", "componentType"]),
        Index(value = ["linkedExamId"])
    ]
)
data class GradeActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val classId: Long,
    val quarter: Int = 1,
    val componentType: String, // "WW", "PT", "QA"
    val title: String,
    val maxScore: Double,
    val dateMillis: Long = System.currentTimeMillis(),
    val linkedExamId: Long? = null
)

@Immutable
@Serializable
@Entity(
    tableName = "activity_scores",
    foreignKeys = [
        ForeignKey(
            entity = GradeActivityEntity::class,
            parentColumns = ["id"],
            childColumns = ["activityId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["activityId", "studentId"], unique = true),
        Index(value = ["studentId"])
    ]
)
data class ActivityScoreEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val activityId: Long,
    val studentId: Long,
    val score: Double? = null // null treated as 0 in DepEd e-Class Record
)

/**
 * Projection for Class List home cards with live student & exam counts.
 */
@Immutable
data class ClassWithCounts(
    val id: Long,
    val name: String,
    val subject: String,
    val gradeLevel: String,
    val section: String,
    val schoolYear: String,
    val gradingPreset: String,
    val wwWeight: Double,
    val ptWeight: Double,
    val qaWeight: Double,
    val useTransmutation: Boolean,
    val createdAt: Long,
    val studentCount: Int,
    val examCount: Int
)

/**
 * Full offline JSON backup payload for export/import.
 */
@Serializable
data class FullBackupPayload(
    val version: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val teacherName: String = "",
    val schoolName: String = "",
    val schoolId: String = "",
    val division: String = "",
    val region: String = "",
    val defaultPassingPercent: Int = 75,
    val themePreset: String? = null,
    val customBgHex: String? = null,
    val customCardHex: String? = null,
    val customTextHex: String? = null,
    val customAccentHex: String? = null,
    val customTealHex: String? = null,
    val classes: List<SchoolClassEntity> = emptyList(),
    val students: List<StudentEntity> = emptyList(),
    val competencies: List<CompetencyEntity> = emptyList(),
    val exams: List<ExamEntity> = emptyList(),
    val examItems: List<ExamItemEntity> = emptyList(),
    val scanResults: List<ScanResultEntity> = emptyList(),
    val gradeActivities: List<GradeActivityEntity> = emptyList(),
    val activityScores: List<ActivityScoreEntity> = emptyList()
)
