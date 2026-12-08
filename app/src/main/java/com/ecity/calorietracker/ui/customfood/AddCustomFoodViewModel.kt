package com.ecity.calorietracker.ui.customfood

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.ecity.calorietracker.data.repository.FoodRepository
import com.ecity.calorietracker.domain.validation.CustomFoodField
import com.ecity.calorietracker.domain.validation.CustomFoodValidator
import com.ecity.calorietracker.ui.navigation.Route
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddCustomFoodUiState(
    val name: String = "",
    val servingLabel: String = "",
    val kcal: String = "",
    val category: String? = null,
    val errors: Set<CustomFoodField> = emptySet(),
    val isSaving: Boolean = false,
)

data class CustomFoodSaved(val foodId: String, val name: String)

@HiltViewModel
class AddCustomFoodViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val foodRepository: FoodRepository,
) : ViewModel() {

    private val initialName = savedStateHandle.toRoute<Route.AddCustomFood>().initialName

    private val name = savedStateHandle.getStateFlow(KEY_NAME, initialName)
    private val serving = savedStateHandle.getStateFlow(KEY_SERVING, "")
    private val kcal = savedStateHandle.getStateFlow(KEY_KCAL, "")
    private val category = savedStateHandle.getStateFlow<String?>(KEY_CATEGORY, null)
    private val showErrors = savedStateHandle.getStateFlow(KEY_SHOW_ERRORS, false)
    private val saving = savedStateHandle.getStateFlow(KEY_SAVING, false)

    private val events = Channel<CustomFoodSaved>(Channel.BUFFERED)
    val saved: Flow<CustomFoodSaved> = events.receiveAsFlow()

    val uiState: StateFlow<AddCustomFoodUiState> = combine(
        combine(name, serving, kcal, category, ::Fields),
        showErrors,
        saving,
    ) { f, show, isSaving ->
        AddCustomFoodUiState(
            name = f.name,
            servingLabel = f.serving,
            kcal = f.kcal,
            category = f.category,
            errors = if (show) CustomFoodValidator.validate(f.name, f.serving, f.kcal, f.category) else emptySet(),
            isSaving = isSaving,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AddCustomFoodUiState(name = initialName))

    fun onNameChange(value: String) { savedStateHandle[KEY_NAME] = value.take(CustomFoodValidator.MAX_NAME_LENGTH) }
    fun onServingChange(value: String) { savedStateHandle[KEY_SERVING] = value.take(CustomFoodValidator.MAX_SERVING_LENGTH) }
    fun onKcalChange(value: String) { savedStateHandle[KEY_KCAL] = value.filter(Char::isDigit).take(4) }
    fun onCategoryChange(value: String) { savedStateHandle[KEY_CATEGORY] = value }

    fun save() {
        if (saving.value) return
        val errors = CustomFoodValidator.validate(name.value, serving.value, kcal.value, category.value)
        if (errors.isNotEmpty()) {
            savedStateHandle[KEY_SHOW_ERRORS] = true
            return
        }
        val kcalValue = kcal.value.trim().toInt()
        val categoryValue = category.value ?: return
        savedStateHandle[KEY_SAVING] = true
        viewModelScope.launch {
            val food = foodRepository.addCustomFood(name.value, serving.value, kcalValue, categoryValue)
            events.send(CustomFoodSaved(food.id, food.name))
        }
    }

    private data class Fields(val name: String, val serving: String, val kcal: String, val category: String?)

    private companion object {
        const val KEY_NAME = "name"
        const val KEY_SERVING = "serving"
        const val KEY_KCAL = "kcal"
        const val KEY_CATEGORY = "category"
        const val KEY_SHOW_ERRORS = "showErrors"
        const val KEY_SAVING = "saving"
    }
}
