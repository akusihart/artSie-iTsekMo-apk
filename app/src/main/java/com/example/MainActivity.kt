package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.navigation.AppRoute
import com.example.ui.screens.*
import androidx.compose.runtime.remember
import com.example.ui.theme.TeacherAppTheme
import com.example.ui.viewmodel.AppViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        val app = application as TeacherApplication
        setContent {
            val viewModel: AppViewModel = viewModel(
                factory = AppViewModel.Factory(app.repository, app.settingsStore)
            )
            val settings by viewModel.settings.collectAsState()
            val activePalette = remember(settings) { settings.resolvePalette() }

            LaunchedEffect(activePalette.isDark) {
                val barStyle = if (activePalette.isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            TeacherAppTheme(palette = activePalette) {
                val navController = rememberNavController()

                NavHost(
                    navController = navController,
                    startDestination = AppRoute.Splash,
                    enterTransition = {
                        slideInHorizontally(
                            initialOffsetX = { (it * 0.14f).toInt() },
                            animationSpec = tween(220, easing = FastOutSlowInEasing)
                        ) + fadeIn(animationSpec = tween(180))
                    },
                    exitTransition = {
                        slideOutHorizontally(
                            targetOffsetX = { -(it * 0.08f).toInt() },
                            animationSpec = tween(220, easing = FastOutSlowInEasing)
                        ) + fadeOut(animationSpec = tween(160))
                    },
                    popEnterTransition = {
                        slideInHorizontally(
                            initialOffsetX = { -(it * 0.12f).toInt() },
                            animationSpec = tween(220, easing = FastOutSlowInEasing)
                        ) + fadeIn(animationSpec = tween(180))
                    },
                    popExitTransition = {
                        slideOutHorizontally(
                            targetOffsetX = { (it * 0.14f).toInt() },
                            animationSpec = tween(220, easing = FastOutSlowInEasing)
                        ) + fadeOut(animationSpec = tween(160))
                    }
                ) {
                    composable<AppRoute.Splash> {
                        SplashScreen(
                            settings = settings,
                            onVerifyPin = { pin -> viewModel.settingsStore.verifyPin(pin, settings.pinHash) },
                            onContinueToHome = {
                                navController.navigate(AppRoute.ClassesHome) {
                                    popUpTo(AppRoute.Splash) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable<AppRoute.ClassesHome> {
                        HomeClassesScreen(
                            viewModel = viewModel,
                            onOpenClass = { classId -> navController.navigate(AppRoute.ClassDetail(classId)) },
                            onOpenClassRecord = { classId -> navController.navigate(AppRoute.ClassRecord(classId)) },
                            onOpenScanner = { navController.navigate(AppRoute.OmrScanner()) },
                            onOpenSettings = { navController.navigate(AppRoute.Settings) }
                        )
                    }

                    composable<AppRoute.ClassDetail> { backStackEntry ->
                        val route = backStackEntry.toRoute<AppRoute.ClassDetail>()
                        ClassDetailScreen(
                            classId = route.classId,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onOpenClassRecord = { navController.navigate(AppRoute.ClassRecord(route.classId)) },
                            onCreateExam = { navController.navigate(AppRoute.ExamBuilder(route.classId, 0L)) },
                            onEditExam = { examId -> navController.navigate(AppRoute.ExamBuilder(route.classId, examId)) },
                            onPrintSheets = { examId -> navController.navigate(AppRoute.AnswerSheetPrint(examId)) },
                            onScanExam = { examId -> navController.navigate(AppRoute.OmrScanner(examId, false)) },
                            onViewExamResults = { examId -> navController.navigate(AppRoute.ExamResults(examId)) }
                        )
                    }

                    composable<AppRoute.ExamBuilder> { backStackEntry ->
                        val route = backStackEntry.toRoute<AppRoute.ExamBuilder>()
                        ExamBuilderScreen(
                            classId = route.classId,
                            examId = route.examId,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onScanKeySheet = { examId ->
                                navController.navigate(AppRoute.OmrScanner(examId = examId, keyScanMode = true))
                            },
                            onSavedAndPrint = { savedExamId ->
                                navController.navigate(AppRoute.AnswerSheetPrint(savedExamId)) {
                                    popUpTo(AppRoute.ClassDetail(route.classId)) { inclusive = false }
                                }
                            }
                        )
                    }

                    composable<AppRoute.AnswerSheetPrint> { backStackEntry ->
                        val route = backStackEntry.toRoute<AppRoute.AnswerSheetPrint>()
                        AnswerSheetPrintScreen(
                            examId = route.examId,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<AppRoute.OmrScanner> { backStackEntry ->
                        val route = backStackEntry.toRoute<AppRoute.OmrScanner>()
                        OmrScannerScreen(
                            initialExamId = route.examId,
                            keyScanMode = route.keyScanMode,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onOpenExamResults = { examId ->
                                navController.navigate(AppRoute.ExamResults(examId)) {
                                    popUpTo(AppRoute.OmrScanner(route.examId, route.keyScanMode)) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable<AppRoute.ExamResults> { backStackEntry ->
                        val route = backStackEntry.toRoute<AppRoute.ExamResults>()
                        ExamResultsScreen(
                            examId = route.examId,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onOpenScanner = { navController.navigate(AppRoute.OmrScanner(route.examId, false)) }
                        )
                    }

                    composable<AppRoute.ClassRecord> { backStackEntry ->
                        val route = backStackEntry.toRoute<AppRoute.ClassRecord>()
                        ClassRecordScreen(
                            classId = route.classId,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<AppRoute.Settings> {
                        SettingsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
