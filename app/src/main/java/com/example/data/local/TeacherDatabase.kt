package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SchoolClassEntity::class,
        StudentEntity::class,
        CompetencyEntity::class,
        ExamEntity::class,
        ExamItemEntity::class,
        ScanResultEntity::class,
        GradeActivityEntity::class,
        ActivityScoreEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TeacherDatabase : RoomDatabase() {
    abstract fun schoolClassDao(): SchoolClassDao
    abstract fun studentDao(): StudentDao
    abstract fun competencyDao(): CompetencyDao
    abstract fun examDao(): ExamDao
    abstract fun examItemDao(): ExamItemDao
    abstract fun scanResultDao(): ScanResultDao
    abstract fun gradeActivityDao(): GradeActivityDao
    abstract fun activityScoreDao(): ActivityScoreDao

    companion object {
        @Volatile
        private var INSTANCE: TeacherDatabase? = null

        // Example future migration hook preserved for clean schema upgrades
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Future schema additions go here without losing teacher records
            }
        }

        fun getInstance(context: Context): TeacherDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    TeacherDatabase::class.java,
                    "teacher_app_deped.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
