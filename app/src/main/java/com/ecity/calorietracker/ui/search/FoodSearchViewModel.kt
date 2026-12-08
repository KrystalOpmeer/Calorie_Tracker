package com.ecity.calorietracker.ui.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.ecity.calorietracker.data.local.entity.FoodEntity
import com.ecity.calorietracker.data.repository.FoodRepository
import com.ecity.calorietracker.data.repository.LogRepository
import com.ecity.calorietracker.data.seed.CatalogLoader
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.domain.model.Servings
import com.ecity.calorietracker.ui.common.FoodSheetUi
import com.ecity.calorietracker.ui.common.displayCuisine
import com.ecity.calorietracker.ui.navigation.Route
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

enum class SearchTab { RECENT, FAVOURITES }

/** Result of the last completed search, tagged with the query/category it answered. */
data class SearchResults(
    val query: String = "",
    val category: String? = null,
    val foods: List<FoodEntity> = emptyList(),
)

data class FoodSearchUiState(
    val isCatalogReady: Boolean = true,
    /** Loading the catalogue failed; show an error with Retry instead of the spinner. */
    val catalogLoadFailed: Boolean = false,
    val query: String = "",
    val category: String? = null,
    val categories: List<String> = emptyList(),
    val tab: SearchTab = SearchTab.RECENT,
    val recent: List<FoodEntity> = emptyList(),
    val favourites: List<FoodEntity> = emptyList(),
    val results: List<FoodEntity> = emptyList(),
    /** True while the visible results are not yet for the current query. */
    val isSearching: Boolean = false,
    val sheet: FoodSheetUi? = null,
) {
    val showNoResults: Boolean
        get() = query.isNotBlank() && !isSearching && results.isEmpty() && isCatalogReady
}

sealed interface FoodSearchEvent {
    data class Added(val foodName: String, val meal: Meal) : FoodSearchEvent
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class FoodSearchViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val foodRepository: FoodRepository,
    private val logRepository: LogRepository,
    private val catalogLoader: CatalogLoader,
    private val clock: Clock,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<Route.FoodSearch>()

    /** The day the food is logged to: the route's date, or today. */
    private val date: LocalDate = route.date?.let(LocalDate::parse) ?: LocalDate.now(clock)

    private val defaultMeal: Meal =
        route.meal?.let { runCatching { Meal.valueOf(it) }.getOrNull() } ?: Meal.defaultFor(LocalTime.now(clock))

    // Everything the user can change is kept in SavedStateHandle so it survives process death.
    private val query = savedStateHandle.getStateFlow(KEY_QUERY, "")
    private val category = savedStateHandle.getStateFlow<String?>(KEY_CATEGORY, null)
    private val tab = savedStateHandle.getStateFlow(KEY_TAB, SearchTab.RECENT.name)
    private val selectedFoodId = savedStateHandle.getStateFlow<String?>(KEY_SELECTED, null)
    private val servings = savedStateHandle.getStateFlow(KEY_SERVINGS, Servings.DEFAULT)
    private val meal = savedStateHandle.getStateFlow(KEY_MEAL, defaultMeal.name)

    private val events = Channel<FoodSearchEvent>(Channel.BUFFERED)
    val eventFlow: Flow<FoodSearchEvent> = events.receiveAsFlow()

    private val results: Flow<SearchResults> =
        combine(query, category, foodRepository.isCatalogReady) { q, c, ready -> Triple(q, c, ready) }
            .debounce { (q, _, _) -> if (q.isBlank()) 0L else DEBOUNCE_MS }
            .distinctUntilChanged()
            .mapLatest { (q, c, ready) ->
                if (q.isBlank() || !ready) SearchResults(q, c) else SearchResults(q, c, foodRepository.search(q, c))
            }

    private val sheet: Flow<FoodSheetUi?> = selectedFoodId.flatMapLatest { id ->
        if (id == null) {
            flowOf(null)
        } else {
            combine(
                foodRepository.observeFood(id),
                foodRepository.observeIsFavourite(id),
                servings,
                meal,
            ) { food, fav, s, m ->
                food?.let {
                    FoodSheetUi(
                        name = it.name,
                        cuisine = displayCuisine(it.cuisine),
                        category = it.category,
                        servingLabel = it.servingLabel,
                        kcalPerServing = it.kcalPerServing,
                        servings = s,
                        meal = Meal.valueOf(m),
                        isFavourite = fav,
                        isEdit = false,
                    )
                }
            }
        }
    }

    private val lists = combine(
        foodRepository.observeRecent(),
        foodRepository.observeFavourites(),
        foodRepository.observeTopCategories(),
        combine(foodRepository.isCatalogReady, foodRepository.catalogLoadFailed, ::Pair),
    ) { recent, favourites, categories, (ready, failed) -> Lists(recent, favourites, categories, ready, failed) }

    private val inputs = combine(query, category, tab) { q, c, t -> Inputs(q, c, SearchTab.valueOf(t)) }

    val uiState: StateFlow<FoodSearchUiState> =
        combine(inputs, lists, results, sheet) { input, l, r, s ->
            val upToDate = r.query == input.query && r.category == input.category
            FoodSearchUiState(
                isCatalogReady = l.ready,
                catalogLoadFailed = !l.ready && l.failed,
                query = input.query,
                category = input.category,
                categories = l.categories,
                tab = input.tab,
                recent = l.recent,
                favourites = l.favourites,
                // While a new search is in flight the previous results stay visible (no flicker).
                results = if (input.query.isBlank()) emptyList() else r.foods,
                isSearching = input.query.isNotBlank() && !upToDate,
                sheet = s,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FoodSearchUiState())

    fun retryCatalogLoad() {
        viewModelScope.launch { catalogLoader.retry() }
    }

    fun onQueryChange(value: String) {
        savedStateHandle[KEY_QUERY] = value.take(MAX_QUERY_LENGTH)
    }

    fun onCategorySelected(value: String?) {
        savedStateHandle[KEY_CATEGORY] = value
    }

    fun onTabSelected(value: SearchTab) {
        savedStateHandle[KEY_TAB] = value.name
    }

    fun onFoodSelected(foodId: String) {
        savedStateHandle[KEY_SERVINGS] = Servings.DEFAULT
        savedStateHandle[KEY_MEAL] = defaultMeal.name
        savedStateHandle[KEY_SELECTED] = foodId
    }

    /** Shows [foodId] (e.g. a just-created custom food) with [query] in the box and its sheet open. */
    fun openFood(foodId: String, query: String) {
        savedStateHandle[KEY_QUERY] = query.take(MAX_QUERY_LENGTH)
        onFoodSelected(foodId)
    }

    fun onServingsChange(value: Double) {
        savedStateHandle[KEY_SERVINGS] = Servings.sanitize(value)
    }

    fun onMealChange(value: Meal) {
        savedStateHandle[KEY_MEAL] = value.name
    }

    fun onDismissSheet() {
        savedStateHandle[KEY_SELECTED] = null
    }

    fun onToggleFavourite() {
        val id = selectedFoodId.value ?: return
        viewModelScope.launch {
            val current = foodRepository.observeIsFavourite(id).first()
            foodRepository.setFavourite(id, !current)
        }
    }

    fun onAddConfirmed() {
        val id = selectedFoodId.value ?: return
        val s = servings.value
        val m = Meal.valueOf(meal.value)
        savedStateHandle[KEY_SELECTED] = null
        viewModelScope.launch {
            val food = foodRepository.getFood(id) ?: return@launch
            logRepository.addEntry(date, m, food, s)
            events.send(FoodSearchEvent.Added(food.name, m))
        }
    }

    private data class Inputs(val query: String, val category: String?, val tab: SearchTab)

    private data class Lists(
        val recent: List<FoodEntity>,
        val favourites: List<FoodEntity>,
        val categories: List<String>,
        val ready: Boolean,
        val failed: Boolean,
    )

    companion object {
        const val DEBOUNCE_MS = 150L

        /** Navigation-result key: id of a custom food just created from this search screen. */
        const val RESULT_NEW_FOOD_ID = "newCustomFoodId"

        private const val MAX_QUERY_LENGTH = 100
        private const val KEY_QUERY = "query"
        private const val KEY_CATEGORY = "category"
        private const val KEY_TAB = "tab"
        private const val KEY_SELECTED = "selectedFoodId"
        private const val KEY_SERVINGS = "servings"
        private const val KEY_MEAL = "meal"
    }
}
