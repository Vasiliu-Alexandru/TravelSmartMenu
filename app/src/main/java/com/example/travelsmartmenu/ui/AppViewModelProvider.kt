package com.example.travelsmartmenu.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.travelsmartmenu.data.AppContainer
import com.example.travelsmartmenu.data.TravelSmartMenuApp
import com.example.travelsmartmenu.ui.dish.DishDetailViewModel
import com.example.travelsmartmenu.ui.journal.JournalEditViewModel
import com.example.travelsmartmenu.ui.journal.JournalViewModel
import com.example.travelsmartmenu.ui.onboarding.OnboardingViewModel
import com.example.travelsmartmenu.ui.profile.ProfileViewModel
import com.example.travelsmartmenu.ui.results.ResultsViewModel
import com.example.travelsmartmenu.ui.scan.ScanViewModel
import com.example.travelsmartmenu.ui.search.SearchViewModel

/** Creates every screen's ViewModel with its repositories. */
object AppViewModelProvider {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer { MainViewModel(container().preferences) }
        initializer { OnboardingViewModel(container().preferences) }
        initializer { ScanViewModel(container()) }
        initializer { ResultsViewModel(container()) }
        initializer { DishDetailViewModel(createSavedStateHandle(), container()) }
        initializer { SearchViewModel(container()) }
        initializer { JournalViewModel(container()) }
        initializer { JournalEditViewModel(createSavedStateHandle(), container()) }
        initializer { ProfileViewModel(container()) }
    }

    private fun CreationExtras.container(): AppContainer =
        (this[APPLICATION_KEY] as TravelSmartMenuApp).container
}
