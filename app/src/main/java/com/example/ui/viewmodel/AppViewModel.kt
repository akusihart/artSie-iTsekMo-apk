package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.repository.TeacherRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class AppViewModel(
    val repository: TeacherRepository,
    val settingsStore: SettingsDataStore
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val classesWithCounts: StateFlow<List<ClassWithCounts>> = repository.observeClassesWithCounts()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allExams: StateFlow<List<ExamEntity>> = repository.observeAllExams()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Temporarily holds scanned answers when scanning an Answer Key sheet
    private val _scannedKeyBuffer = MutableStateFlow<Map<Int, String>?>(null)
    val scannedKeyBuffer: StateFlow<Map<Int, String>?> = _scannedKeyBuffer.asStateFlow()

    fun setScannedKeyBuffer(map: Map<Int, String>?) {
        _scannedKeyBuffer.value = map
    }

    fun saveClass(schoolClass: SchoolClassEntity, onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.saveClass(schoolClass)
            onDone(id)
        }
    }

    fun deleteClass(classId: Long) {
        viewModelScope.launch { repository.deleteClass(classId) }
    }

    fun seedSampleClass(onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.seedSampleDepEdClass()
            onDone(id)
        }
    }

    fun saveStudent(student: StudentEntity) {
        viewModelScope.launch { repository.saveStudent(student) }
    }

    fun deleteStudent(studentId: Long) {
        viewModelScope.launch { repository.deleteStudent(studentId) }
    }

    fun importStudents(classId: Long, students: List<StudentEntity>, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            val count = repository.importStudents(classId, students)
            onDone(count)
        }
    }

    fun saveCompetency(competency: CompetencyEntity) {
        viewModelScope.launch { repository.saveCompetency(competency) }
    }

    fun deleteCompetency(competency: CompetencyEntity) {
        viewModelScope.launch { repository.deleteCompetency(competency) }
    }

    fun saveExam(exam: ExamEntity, items: List<ExamItemEntity>, onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.saveExamWithItems(exam, items)
            onDone(id)
        }
    }

    fun deleteExam(examId: Long) {
        viewModelScope.launch { repository.deleteExam(examId) }
    }

    fun saveActivity(activity: GradeActivityEntity) {
        viewModelScope.launch { repository.saveActivity(activity) }
    }

    fun deleteActivity(activity: GradeActivityEntity) {
        viewModelScope.launch { repository.deleteActivity(activity) }
    }

    fun setActivityScore(activityId: Long, studentId: Long, score: Double?) {
        viewModelScope.launch { repository.setActivityScore(activityId, studentId, score) }
    }

    fun updateScanAnswers(scanId: Long, answers: List<ScannedItemAnswer>) {
        viewModelScope.launch { repository.updateScanAnswersAndRegrade(scanId, answers) }
    }

    fun deleteScan(scanId: Long) {
        viewModelScope.launch { repository.deleteScan(scanId) }
    }

    class Factory(
        private val repository: TeacherRepository,
        private val settingsStore: SettingsDataStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppViewModel(repository, settingsStore) as T
        }
    }
}
