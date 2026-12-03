package com.example.travelsmartmenu.data

import android.app.Application
import android.content.Context
import com.example.travelsmartmenu.data.dishes.DishDatabase
import com.example.travelsmartmenu.data.journal.JournalDatabase
import com.example.travelsmartmenu.data.prefs.UserPreferencesRepository
import com.example.travelsmartmenu.domain.UnderstoodLine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The last scanned menu, shared by the scanner, results and dish screens. Kept in memory only. */
class ScanSession {
    data class Result(
        val lines: List<UnderstoodLine>,
        /** Province where the menu was scanned (GPS or manual), if known. */
        val provinceCode: String?,
        val latitude: Double?,
        val longitude: Double?,
    )

    private val _result = MutableStateFlow<Result?>(null)
    val result: StateFlow<Result?> = _result.asStateFlow()

    fun set(result: Result) {
        _result.value = result
    }
}

/** Creates the app's single instances (manual dependency injection). */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    private val dishDatabase = DishDatabase.create(context)
    private val journalDatabase = JournalDatabase.create(context)

    val preferences = UserPreferencesRepository(context)
    val dishes = DishRepository(context, dishDatabase.dishDao())
    val journal = JournalRepository(journalDatabase.journalDao(), preferences)
    val location = LocationRepository(context)
    val scanSession = ScanSession()
}

class TravelSmartMenuApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
