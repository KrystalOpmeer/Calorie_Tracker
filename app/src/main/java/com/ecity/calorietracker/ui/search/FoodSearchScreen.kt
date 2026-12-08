package com.ecity.calorietracker.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ecity.calorietracker.R
import com.ecity.calorietracker.data.local.entity.FoodEntity
import com.ecity.calorietracker.ui.common.FoodDetailSheet

@Composable
fun FoodSearchScreen(
    onBack: () -> Unit,
    onAdded: () -> Unit,
    onAddCustomFood: (initialName: String) -> Unit,
    viewModel: FoodSearchViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is FoodSearchEvent.Added -> onAdded()
            }
        }
    }

    FoodSearchContent(
        state = state,
        onBack = onBack,
        onQueryChange = viewModel::onQueryChange,
        onCategorySelected = viewModel::onCategorySelected,
        onTabSelected = viewModel::onTabSelected,
        onFoodSelected = viewModel::onFoodSelected,
        onAddCustomFood = { onAddCustomFood(state.query.trim()) },
        onRetryCatalog = viewModel::retryCatalogLoad,
    )

    state.sheet?.let { sheet ->
        FoodDetailSheet(
            state = sheet,
            onServingsChange = viewModel::onServingsChange,
            onMealChange = viewModel::onMealChange,
            onToggleFavourite = viewModel::onToggleFavourite,
            onConfirm = viewModel::onAddConfirmed,
            onDismiss = viewModel::onDismissSheet,
        )
    }
}

@Composable
fun FoodSearchContent(
    state: FoodSearchUiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategorySelected: (String?) -> Unit,
    onTabSelected: (SearchTab) -> Unit,
    onFoodSelected: (String) -> Unit,
    onAddCustomFood: () -> Unit,
    onRetryCatalog: () -> Unit = {},
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = { SearchBar(state.query, onBack, onQueryChange) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) {
            when {
                state.catalogLoadFailed -> CatalogErrorState(onRetryCatalog)
                !state.isCatalogReady -> PreparingState()
                state.query.isBlank() -> EmptyQueryContent(state, onTabSelected, onFoodSelected)
                else -> SearchResultsContent(state, onCategorySelected, onFoodSelected, onAddCustomFood)
            }
        }
    }
}

@Composable
private fun SearchBar(query: String, onBack: () -> Unit, onQueryChange: (String) -> Unit) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // Autofocus once, not again after rotation if the user dismissed the keyboard.
    var focused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!focused) {
            focusRequester.requestFocus()
            focused = true
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
        }
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_clear_search))
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                imeAction = ImeAction.Search,
            ),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        )
    }
}

@Composable
private fun PreparingState() {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.preparing_food_database), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun CatalogErrorState(onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.catalog_load_failed),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Button(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.retry)) }
    }
}

@Composable
private fun EmptyQueryContent(
    state: FoodSearchUiState,
    onTabSelected: (SearchTab) -> Unit,
    onFoodSelected: (String) -> Unit,
) {
    PrimaryTabRow(selectedTabIndex = state.tab.ordinal) {
        Tab(
            selected = state.tab == SearchTab.RECENT,
            onClick = { onTabSelected(SearchTab.RECENT) },
            text = { Text(stringResource(R.string.tab_recent)) },
        )
        Tab(
            selected = state.tab == SearchTab.FAVOURITES,
            onClick = { onTabSelected(SearchTab.FAVOURITES) },
            text = { Text(stringResource(R.string.tab_favourites)) },
        )
    }
    val (foods, emptyText) = when (state.tab) {
        SearchTab.RECENT -> state.recent to R.string.recent_empty
        SearchTab.FAVOURITES -> state.favourites to R.string.favourites_empty
    }
    if (foods.isEmpty()) {
        CenteredMessage(stringResource(emptyText))
    } else {
        FoodList(foods, onFoodSelected)
    }
}

@Composable
private fun SearchResultsContent(
    state: FoodSearchUiState,
    onCategorySelected: (String?) -> Unit,
    onFoodSelected: (String) -> Unit,
    onAddCustomFood: () -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = state.category == null,
                onClick = { onCategorySelected(null) },
                label = { Text(stringResource(R.string.category_all)) },
            )
        }
        items(state.categories, key = { it }) { category ->
            FilterChip(
                selected = state.category == category,
                onClick = { onCategorySelected(if (state.category == category) null else category) },
                label = { Text(category) },
            )
        }
    }
    Box(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        if (state.isSearching) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    if (state.showNoResults) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.no_results, state.query.trim()),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onAddCustomFood) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(stringResource(R.string.add_custom_food), Modifier.padding(start = 8.dp))
            }
        }
    } else {
        FoodList(state.results, onFoodSelected)
    }
}

@Composable
private fun FoodList(foods: List<FoodEntity>, onFoodSelected: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(foods, key = { it.id }) { food ->
            FoodRow(food, onClick = { onFoodSelected(food.id) })
            HorizontalDivider()
        }
    }
}

@Composable
private fun FoodRow(food: FoodEntity, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClickLabel = stringResource(R.string.cd_choose_food), onClick = onClick),
        headlineContent = { Text(food.name) },
        supportingContent = { Text(food.servingLabel) },
        trailingContent = {
            Text(
                stringResource(R.string.kcal_value, food.kcalPerServing),
                style = MaterialTheme.typography.labelLarge,
            )
        },
    )
}

@Composable
private fun CenteredMessage(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
