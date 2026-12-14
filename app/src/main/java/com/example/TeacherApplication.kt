package com.example

import android.app.Application
import com.example.data.local.SettingsDataStore
import com.example.data.local.TeacherDatabase
import com.example.data.repository.TeacherRepository

class TeacherApplication : Application() {
    val database: TeacherDatabase by lazy { TeacherDatabase.getInstance(this) }
    val repository: TeacherRepository by lazy { TeacherRepository(database) }
    val settingsStore: SettingsDataStore by lazy { SettingsDataStore(this) }
}
