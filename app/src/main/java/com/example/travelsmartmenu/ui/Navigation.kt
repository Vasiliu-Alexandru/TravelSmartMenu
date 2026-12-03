package com.example.travelsmartmenu.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.travelsmartmenu.data.prefs.UserPreferencesRepository
import com.example.travelsmartmenu.data.prefs.UserSettings
import com.example.travelsmartmenu.ui.common.LocalRomanian
import com.example.travelsmartmenu.ui.common.t
import com.example.travelsmartmenu.ui.dish.DishDetailScreen
import com.example.travelsmartmenu.ui.journal.JournalEditScreen
import com.example.travelsmartmenu.ui.journal.JournalScreen
import com.example.travelsmartmenu.ui.onboarding.OnboardingScreen
import com.example.travelsmartmenu.ui.onboarding.OnboardingViewModel
import com.example.travelsmartmenu.ui.profile.ProfileScreen
import com.example.travelsmartmenu.ui.results.ResultsScreen
import com.example.travelsmartmenu.ui.scan.ScanScreen
import com.example.travelsmartmenu.ui.search.SearchScreen
import com.example.travelsmartmenu.ui.theme.Cream
import com.example.travelsmartmenu.ui.theme.DarkGreen
import com.example.travelsmartmenu.ui.theme.Sage
import com.example.travelsmartmenu.ui.theme.TextMuted
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** App-wide state: the settings decide the language and whether the first page is shown. */
class MainViewModel(preferences: UserPreferencesRepository) : ViewModel() {
    /** Null until the saved settings are read, so the app never flashes the wrong start screen. */
    val settings: StateFlow<UserSettings?> = preferences.settings
        .map<UserSettings, UserSettings?> { it }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

object Routes {
    const val ONBOARDING = "onboarding"
    const val SCAN = "scan"
    const val RESULTS = "results"
    const val SEARCH = "search"
    const val JOURNAL = "journal"
    const val PROFILE = "profile"

    /** Dish page: a dish from the database and/or a line of the last scanned menu (-1 = none). */
    const val DISH = "dish?dishId={dishId}&line={line}"
    fun dish(dishId: Int? = null, line: Int? = null) = "dish?dishId=${dishId ?: -1}&line=${line ?: -1}"

    /** Journal form: edit an entry, or create one from a dish / scanned line / nothing. */
    const val JOURNAL_EDIT = "journal/edit?entryId={entryId}&dishId={dishId}&line={line}&variation={variation}"
    fun journalEdit(entryId: Long? = null, dishId: Int? = null, line: Int? = null, variation: String? = null) =
        "journal/edit?entryId=${entryId ?: -1}&dishId=${dishId ?: -1}&line=${line ?: -1}&variation=${android.net.Uri.encode(variation.orEmpty())}"
}

private data class Tab(val route: String, val en: String, val ro: String, val icon: ImageVector)

private val TABS = listOf(
    Tab(Routes.SCAN, "Scan", "Scanează", Icons.Default.CameraAlt),
    Tab(Routes.SEARCH, "Search", "Caută", Icons.Default.Search),
    Tab(Routes.JOURNAL, "Journal", "Jurnal", Icons.Default.MenuBook),
    Tab(Routes.PROFILE, "Taste", "Gust", Icons.Default.Person),
)

@Composable
fun TravelSmartMenuRoot(mainViewModel: MainViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val loaded = settings ?: run {
        Box(Modifier.fillMaxSize())
        return
    }
    // Decided once per launch: later settings changes (e.g. finishing the first page) must not rebuild the graph.
    val start = androidx.compose.runtime.remember { if (loaded.onboardingDone) Routes.SCAN else Routes.ONBOARDING }
    CompositionLocalProvider(LocalRomanian provides loaded.isRomanian) {
        AppNavHost(startDestination = start)
    }
}

@Composable
private fun AppNavHost(startDestination: String, nav: NavHostController = rememberNavController()) {
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = TABS.any { it.route == route }

    Scaffold(
        containerColor = Cream,
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = Color.White) {
                    for (tab in TABS) {
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { nav.navigateToTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(t(tab.en, tab.ro)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = DarkGreen,
                                selectedTextColor = DarkGreen,
                                indicatorColor = Sage,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = startDestination, modifier = Modifier.padding(bottom = padding.calculateBottomPadding())) {
            composable(Routes.ONBOARDING) {
                val vm: OnboardingViewModel = viewModel(factory = AppViewModelProvider.Factory)
                OnboardingScreen(viewModel = vm, onScanMenuClick = {
                    vm.finish {
                        nav.navigate(Routes.SCAN) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                    }
                })
            }
            composable(Routes.SCAN) {
                ScanScreen(
                    onResults = { nav.navigate(Routes.RESULTS) },
                    onTypeName = { nav.navigateToTab(Routes.SEARCH) },
                )
            }
            composable(Routes.RESULTS) {
                ResultsScreen(
                    onBack = { nav.popBackStack() },
                    onOpenLine = { index, dishId -> nav.navigate(Routes.dish(dishId, index)) },
                )
            }
            composable(
                Routes.DISH,
                arguments = listOf(
                    navArgument("dishId") { type = NavType.IntType; defaultValue = -1 },
                    navArgument("line") { type = NavType.IntType; defaultValue = -1 },
                ),
            ) {
                DishDetailScreen(
                    onBack = { nav.popBackStack() },
                    onAteThis = { dishId, line, variation ->
                        nav.navigate(Routes.journalEdit(dishId = dishId, line = line, variation = variation))
                    },
                )
            }
            composable(Routes.SEARCH) {
                SearchScreen(onOpenDish = { nav.navigate(Routes.dish(it)) })
            }
            composable(Routes.JOURNAL) {
                JournalScreen(
                    onOpenEntry = { nav.navigate(Routes.journalEdit(entryId = it)) },
                    onAdd = { nav.navigate(Routes.journalEdit()) },
                )
            }
            composable(
                Routes.JOURNAL_EDIT,
                arguments = listOf(
                    navArgument("entryId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("dishId") { type = NavType.IntType; defaultValue = -1 },
                    navArgument("line") { type = NavType.IntType; defaultValue = -1 },
                    navArgument("variation") { type = NavType.StringType; defaultValue = "" },
                ),
            ) {
                JournalEditScreen(
                    onDone = { nav.popBackStack() },
                    onSavedNew = {
                        // After "I ate this", show the journal so the new entry is visible.
                        nav.navigate(Routes.JOURNAL) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(Routes.PROFILE) {
                ProfileScreen(onShowIntro = {
                    nav.navigate(Routes.ONBOARDING) { popUpTo(nav.graph.findStartDestination().id) { inclusive = true } }
                })
            }
        }
    }
}

private fun NavHostController.navigateToTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
