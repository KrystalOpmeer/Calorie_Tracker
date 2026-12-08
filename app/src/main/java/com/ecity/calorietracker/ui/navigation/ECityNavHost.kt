package com.ecity.calorietracker.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ecity.calorietracker.R
import com.ecity.calorietracker.ui.customfood.AddCustomFoodScreen
import com.ecity.calorietracker.ui.onboarding.OnboardingScreen
import com.ecity.calorietracker.ui.profile.ProfileScreen
import com.ecity.calorietracker.ui.progress.ProgressScreen
import com.ecity.calorietracker.ui.search.FoodSearchScreen
import com.ecity.calorietracker.ui.search.FoodSearchViewModel
import com.ecity.calorietracker.ui.today.TodayScreen
import kotlinx.coroutines.flow.filterNotNull
import kotlin.reflect.KClass

private data class TopLevelDestination(
    val route: Route,
    val routeClass: KClass<out Route>,
    val icon: ImageVector,
    @StringRes val label: Int,
    @StringRes val contentDescription: Int,
)

private val topLevelDestinations = listOf(
    TopLevelDestination(Route.Today, Route.Today::class, Icons.Filled.Today, R.string.nav_today, R.string.cd_nav_today),
    TopLevelDestination(Route.Progress, Route.Progress::class, Icons.AutoMirrored.Filled.ShowChart, R.string.nav_progress, R.string.cd_nav_progress),
    TopLevelDestination(Route.Profile, Route.Profile::class, Icons.Filled.Person, R.string.nav_profile, R.string.cd_nav_profile),
)

private const val RESULT_NEW_FOOD_NAME = "newCustomFoodName"

@Composable
fun ECityNavHost(startDestination: Route) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = topLevelDestinations.any { dest -> currentDestination?.hasRoute(dest.routeClass) == true }

    Scaffold(
        // Each screen handles status-bar/IME insets itself; this Scaffold only reserves the bottom bar.
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    topLevelDestinations.forEach { dest ->
                        val selected = currentDestination?.hierarchy?.any { it.hasRoute(dest.routeClass) } == true
                        val description = stringResource(dest.contentDescription)
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(dest.route) {
                                    // Today is always the root once onboarding is done.
                                    popUpTo(Route.Today) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(dest.icon, contentDescription = description) },
                            label = { Text(stringResource(dest.label)) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable<Route.Today> {
                TodayScreen(
                    onAddFood = { meal, date ->
                        navController.navigate(Route.FoodSearch(meal = meal?.name, date = date.toString()))
                    },
                )
            }
            composable<Route.Progress> { ProgressScreen() }
            composable<Route.Profile> {
                ProfileScreen(onAddCustomFood = { navController.navigate(Route.AddCustomFood()) })
            }
            composable<Route.Onboarding> {
                OnboardingScreen(
                    onFinished = {
                        navController.navigate(Route.Today) {
                            popUpTo<Route.Onboarding> { inclusive = true }
                        }
                    },
                )
            }
            composable<Route.FoodSearch> { entry ->
                val searchViewModel: FoodSearchViewModel = hiltViewModel()
                // Result from AddCustomFood: open the new food ready to log.
                LaunchedEffect(entry) {
                    entry.savedStateHandle
                        .getStateFlow<String?>(FoodSearchViewModel.RESULT_NEW_FOOD_ID, null)
                        .filterNotNull()
                        .collect { id ->
                            entry.savedStateHandle.remove<String>(FoodSearchViewModel.RESULT_NEW_FOOD_ID)
                            val name = entry.savedStateHandle.remove<String>(RESULT_NEW_FOOD_NAME).orEmpty()
                            searchViewModel.openFood(id, name)
                        }
                }
                FoodSearchScreen(
                    viewModel = searchViewModel,
                    onBack = { navController.navigateUp() },
                    onAdded = { navController.navigateUp() },
                    onAddCustomFood = { name ->
                        navController.navigate(Route.AddCustomFood(initialName = name))
                    },
                )
            }
            composable<Route.AddCustomFood> {
                AddCustomFoodScreen(
                    onBack = { navController.navigateUp() },
                    onSaved = { foodId, name ->
                        // Opened from search: show the new food's detail sheet there, ready to log.
                        val previous = navController.previousBackStackEntry
                        if (previous?.destination?.hasRoute(Route.FoodSearch::class) == true) {
                            previous.savedStateHandle[RESULT_NEW_FOOD_NAME] = name
                            previous.savedStateHandle[FoodSearchViewModel.RESULT_NEW_FOOD_ID] = foodId
                        }
                        navController.navigateUp()
                    },
                )
            }
        }
    }
}
