package com.ecity.calorietracker.ui.today

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ecity.calorietracker.data.local.entity.LogEntryEntity
import com.ecity.calorietracker.data.local.entity.LoggedFood
import com.ecity.calorietracker.data.repository.FoodRepository
import com.ecity.calorietracker.data.repository.LogRepository
import com.ecity.calorietracker.data.repository.ProfileRepository
import com.ecity.calorietracker.domain.model.DaySummary
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.domain.model.Servings
import com.ecity.calorietracker.ui.common.FoodSheetUi
import com.ecity.calorietracker.ui.common.displayCuisine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class MealSection(
    val meal: Meal,
    val totalKcal: Int,
    val entries: List<LoggedFood>,
)

data class TodayUiState(
    val date: LocalDate,
    val today: LocalDate,
    val summary: DaySummary = DaySummary(emptyMap(), 0),
    val meals: List<MealSection> = Meal.entries.map { MealSection(it, 0, emptyList()) },
    val isLoading: Boolean = true,
    val sheet: FoodSheetUi? = null,
) {
    val isToday: Boolean get() = date == today
    val isYesterday: Boolean get() = date == today.minusDays(1)
    val canGoForward: Boolean get() = date < today
}

sealed interface TodayEvent {
    data class Deleted(val foodName: String) : TodayEvent
    data class Copied(val count: Int, val meal: Meal) : TodayEvent
    data class NothingToCopy(val meal: Meal) : TodayEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val logRepository: LogRepository,
    private val foodRepository: FoodRepository,
    profileRepository: ProfileRepository,
    private val clock: Clock,
) : ViewModel() {

    /** Null means "today", so a restored screen follows the calendar instead of a stale date. */
    private val savedDate = savedStateHandle.getStateFlow<String?>(KEY_DATE, null)
    private val editingId = savedStateHandle.getStateFlow<Long?>(KEY_EDIT_ID, null)
    private val editServings = savedStateHandle.getStateFlow(KEY_EDIT_SERVINGS, Servings.DEFAULT)
    private val editMeal = savedStateHandle.getStateFlow(KEY_EDIT_MEAL, Meal.BREAKFAST.name)

    private val date: Flow<LocalDate> = savedDate.map { it?.let(LocalDate::parse) ?: today() }

    private val events = Channel<TodayEvent>(Channel.BUFFERED)
    val eventFlow: Flow<TodayEvent> = events.receiveAsFlow()

    /** Reverts the last delete or copy; replaced by each new undoable action. */
    private var pendingUndo: (suspend () -> Unit)? = null

    private val day: Flow<TodayUiState> = date.flatMapLatest { d ->
        combine(
            logRepository.observeLoggedFoods(d),
            logRepository.observeMealTotals(d),
            profileRepository.targetKcal,
        ) { entries, totals, target ->
            val totalsByMeal = totals.associate { it.meal to it.kcal }
            val byMeal = entries.groupBy { it.entry.meal }
            TodayUiState(
                date = d,
                today = today(),
                summary = DaySummary(totalsByMeal, target),
                meals = Meal.entries.map { MealSection(it, totalsByMeal[it] ?: 0, byMeal[it].orEmpty()) },
                isLoading = false,
            )
        }
    }

    private val sheet: Flow<FoodSheetUi?> = editingId.flatMapLatest { id ->
        if (id == null) return@flatMapLatest flowOf(null)
        val entry = logRepository.getEntry(id) ?: return@flatMapLatest flowOf(null)
        combine(
            foodRepository.observeFood(entry.foodId),
            foodRepository.observeIsFavourite(entry.foodId),
            editServings,
            editMeal,
        ) { food, fav, s, m ->
            FoodSheetUi(
                name = entry.foodName,
                cuisine = food?.cuisine?.let(::displayCuisine),
                category = food?.category,
                servingLabel = food?.servingLabel,
                kcalPerServing = food?.kcalPerServing ?: perServing(entry),
                servings = s,
                meal = Meal.valueOf(m),
                isFavourite = if (food != null) fav else null,
                isEdit = true,
            )
        }
    }

    val uiState: StateFlow<TodayUiState> = combine(day, sheet) { d, s -> d.copy(sheet = s) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            TodayUiState(date = today(), today = today()),
        )

    private fun today(): LocalDate = LocalDate.now(clock)

    private fun currentDate(): LocalDate = savedDate.value?.let(LocalDate::parse) ?: today()

    private fun setDate(value: LocalDate) {
        savedStateHandle[KEY_DATE] = if (value == today()) null else value.toString()
    }

    fun previousDay() = setDate(currentDate().minusDays(1))

    fun nextDay() {
        val next = currentDate().plusDays(1)
        if (next <= today()) setDate(next)
    }

    fun goToToday() = setDate(today())

    fun onEntryClicked(entry: LogEntryEntity) {
        savedStateHandle[KEY_EDIT_SERVINGS] = entry.servings
        savedStateHandle[KEY_EDIT_MEAL] = entry.meal.name
        savedStateHandle[KEY_EDIT_ID] = entry.id
    }

    fun onEditServingsChange(value: Double) {
        savedStateHandle[KEY_EDIT_SERVINGS] = Servings.sanitize(value)
    }

    fun onEditMealChange(value: Meal) {
        savedStateHandle[KEY_EDIT_MEAL] = value.name
    }

    fun onDismissEdit() {
        savedStateHandle[KEY_EDIT_ID] = null
    }

    fun onSaveEdit() {
        val id = editingId.value ?: return
        val servings = editServings.value
        val meal = Meal.valueOf(editMeal.value)
        savedStateHandle[KEY_EDIT_ID] = null
        viewModelScope.launch { logRepository.updateEntry(id, servings, meal) }
    }

    fun onToggleFavouriteInEdit() {
        val id = editingId.value ?: return
        viewModelScope.launch {
            val foodId = logRepository.getEntry(id)?.foodId ?: return@launch
            foodRepository.setFavourite(foodId, !foodRepository.observeIsFavourite(foodId).first())
        }
    }

    fun onDeleteFromEdit() {
        val id = editingId.value ?: return
        savedStateHandle[KEY_EDIT_ID] = null
        deleteEntry(id)
    }

    fun deleteEntry(id: Long) {
        viewModelScope.launch {
            val deleted = logRepository.deleteEntry(id) ?: return@launch
            pendingUndo = { logRepository.restoreEntry(deleted) }
            events.send(TodayEvent.Deleted(deleted.foodName))
        }
    }

    /** Copies the same meal from the day before the displayed date onto the displayed date. */
    fun copyPreviousDay(meal: Meal) {
        val target = currentDate()
        viewModelScope.launch {
            val ids = logRepository.copyMeal(target.minusDays(1), target, meal)
            if (ids.isEmpty()) {
                events.send(TodayEvent.NothingToCopy(meal))
            } else {
                pendingUndo = { logRepository.deleteEntries(ids) }
                events.send(TodayEvent.Copied(ids.size, meal))
            }
        }
    }

    fun undo() {
        val action = pendingUndo ?: return
        pendingUndo = null
        viewModelScope.launch { action() }
    }

    private fun perServing(entry: LogEntryEntity): Int =
        if (entry.servings > 0) Math.round(entry.kcal / entry.servings).toInt() else entry.kcal

    companion object {
        private const val KEY_DATE = "date"
        private const val KEY_EDIT_ID = "editEntryId"
        private const val KEY_EDIT_SERVINGS = "editServings"
        private const val KEY_EDIT_MEAL = "editMeal"
    }
}
