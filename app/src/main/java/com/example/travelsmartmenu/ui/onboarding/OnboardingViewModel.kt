package com.example.travelsmartmenu.ui.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.travelsmartmenu.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * State of the first page. Choices survive rotation (ViewModel) and app restarts (DataStore).
 */
class OnboardingViewModel(private val preferences: UserPreferencesRepository) : ViewModel() {
    var selectedCountry by mutableStateOf("China")
        private set

    var tailorToProvince by mutableStateOf(true)
        private set

    var selectedLanguage by mutableStateOf("English")
        private set

    init {
        viewModelScope.launch {
            val saved = preferences.settings.first()
            selectedCountry = saved.country
            tailorToProvince = saved.tailorToProvince
            selectedLanguage = saved.language
        }
    }

    fun updateCountry(country: String) {
        selectedCountry = country
        viewModelScope.launch { preferences.setCountry(country) }
    }

    fun toggleTailorToProvince(checked: Boolean) {
        tailorToProvince = checked
        viewModelScope.launch { preferences.setTailorToProvince(checked) }
    }

    fun updateLanguage(language: String) {
        selectedLanguage = language
        viewModelScope.launch { preferences.setLanguage(language) }
    }

    /** Called by "Scan a menu": the first page is only shown again if the user asks for it. */
    fun finish(onDone: () -> Unit) {
        viewModelScope.launch {
            preferences.setOnboardingDone(true)
            onDone()
        }
    }
}
