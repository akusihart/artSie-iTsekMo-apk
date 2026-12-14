package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable
    data object Splash : AppRoute

    @Serializable
    data object ClassesHome : AppRoute

    @Serializable
    data class ClassDetail(val classId: Long) : AppRoute

    @Serializable
    data class ExamBuilder(val classId: Long, val examId: Long = 0L) : AppRoute

    @Serializable
    data class AnswerSheetPrint(val examId: Long) : AppRoute

    @Serializable
    data class OmrScanner(val examId: Long = 0L, val keyScanMode: Boolean = false) : AppRoute

    @Serializable
    data class ExamResults(val examId: Long) : AppRoute

    @Serializable
    data class ClassRecord(val classId: Long) : AppRoute

    @Serializable
    data object Settings : AppRoute
}
