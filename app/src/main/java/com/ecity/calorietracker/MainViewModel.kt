package com.ecity.calorietracker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ecity.calorietracker.data.repository.ProfileRepository
import com.ecity.calorietracker.domain.model.ThemeMode
import com.ecity.calorietracker.ui.navigation.Route
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take
import javax.inject.Inject

/** App-level state: the first screen (onboarding until a profile exists, then Today) and the theme. */
@HiltViewModel
class MainViewModel @Inject constructor(
    profileRepository: ProfileRepository,
) : ViewModel() {
    /** Null while the profile is loading; fixed after the first value so finishing onboarding doesn't rebuild the graph. */
    val startDestination: StateFlow<Route?> = profileRepository.isOnboarded
        .take(1)
        .map { onboarded -> if (onboarded) Route.Today else Route.Onboarding }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Null until loaded, so the first frame doesn't flash the wrong theme. */
    val themeMode: StateFlow<ThemeMode?> = profileRepository.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
