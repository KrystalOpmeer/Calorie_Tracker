package com.ecity.calorietracker.ui.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ecity.calorietracker.R
import com.ecity.calorietracker.data.local.entity.LoggedFood
import com.ecity.calorietracker.domain.model.DaySummary
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.ui.common.FoodDetailSheet
import com.ecity.calorietracker.ui.common.label
import com.ecity.calorietracker.ui.common.labelRes
import com.ecity.calorietracker.ui.common.servingsText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs

@Composable
fun TodayScreen(
    onAddFood: (meal: Meal?, date: LocalDate) -> Unit,
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            val (message, undoable) = when (event) {
                is TodayEvent.Deleted -> context.getString(R.string.entry_deleted, event.foodName) to true
                is TodayEvent.Copied -> context.resources.getQuantityString(
                    R.plurals.entries_copied, event.count, event.count, context.getString(event.meal.labelRes),
                ) to true
                is TodayEvent.NothingToCopy ->
                    context.getString(R.string.nothing_to_copy, context.getString(event.meal.labelRes)) to false
            }
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = if (undoable) context.getString(R.string.undo) else null,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undo()
        }
    }

    TodayContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onPreviousDay = viewModel::previousDay,
        onNextDay = viewModel::nextDay,
        onGoToToday = viewModel::goToToday,
        onAddFood = { meal -> onAddFood(meal, state.date) },
        onCopyPreviousDay = viewModel::copyPreviousDay,
        onEntryClick = { viewModel.onEntryClicked(it.entry) },
        onEntryDelete = { viewModel.deleteEntry(it.entry.id) },
    )

    state.sheet?.let { sheet ->
        FoodDetailSheet(
            state = sheet,
            onServingsChange = viewModel::onEditServingsChange,
            onMealChange = viewModel::onEditMealChange,
            onToggleFavourite = viewModel::onToggleFavouriteInEdit,
            onConfirm = viewModel::onSaveEdit,
            onDismiss = viewModel::onDismissEdit,
            onDelete = viewModel::onDeleteFromEdit,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayContent(
    state: TodayUiState,
    snackbarHostState: SnackbarHostState,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onGoToToday: () -> Unit,
    onAddFood: (Meal?) -> Unit,
    onCopyPreviousDay: (Meal) -> Unit,
    onEntryClick: (LoggedFood) -> Unit,
    onEntryDelete: (LoggedFood) -> Unit,
) {
    Scaffold(
        // The app-level NavigationBar already handles the bottom inset.
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    val goToTodayLabel = stringResource(R.string.cd_go_to_today)
                    Text(
                        dateTitle(state),
                        modifier = if (state.isToday) {
                            Modifier
                        } else {
                            Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClickLabel = goToTodayLabel, onClick = onGoToToday)
                        },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onPreviousDay) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.cd_previous_day))
                    }
                },
                actions = {
                    IconButton(onClick = onNextDay, enabled = state.canGoForward) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.cd_next_day))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onAddFood(null) }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_add_food))
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "summary") { SummaryCard(state.summary) }
            items(state.meals, key = { it.meal.name }) { section ->
                MealCard(
                    section = section,
                    onAdd = { onAddFood(section.meal) },
                    onCopyPreviousDay = { onCopyPreviousDay(section.meal) },
                    onEntryClick = onEntryClick,
                    onEntryDelete = onEntryDelete,
                )
            }
        }
    }
}

@Composable
private fun dateTitle(state: TodayUiState): String = when {
    state.isToday -> stringResource(R.string.today)
    state.isYesterday -> stringResource(R.string.yesterday)
    else -> remember(state.date) { state.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) }
}

@Composable
private fun SummaryCard(summary: DaySummary) {
    val ringDescription = stringResource(R.string.cd_calorie_ring, summary.eatenKcal, summary.targetKcal)
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(128.dp)
                    .clearAndSetSemantics { contentDescription = ringDescription },
                contentAlignment = Alignment.Center,
            ) {
                CalorieRing(progress = summary.progress, isOver = summary.isOver, modifier = Modifier.fillMaxSize())
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${summary.eatenKcal}", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        stringResource(R.string.eaten_of_target, summary.targetKcal),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (summary.isOver) {
                        stringResource(R.string.kcal_over, abs(summary.remainingKcal))
                    } else {
                        stringResource(R.string.kcal_remaining, summary.remainingKcal)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = if (summary.isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    "${stringResource(R.string.eaten_label)}: ${stringResource(R.string.kcal_value, summary.eatenKcal)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "${stringResource(R.string.target_label)}: ${stringResource(R.string.kcal_value, summary.targetKcal)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CalorieRing(progress: Float, isOver: Boolean, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.outlineVariant
    val fill = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val stroke = 12.dp.toPx()
        val inset = stroke / 2
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        drawArc(track, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke))
        val sweep = 360f * progress.coerceIn(0f, 1f)
        if (sweep > 0f) {
            drawArc(
                fill, startAngle = -90f, sweepAngle = sweep, useCenter = false,
                topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun MealCard(
    section: MealSection,
    onAdd: () -> Unit,
    onCopyPreviousDay: () -> Unit,
    onEntryClick: (LoggedFood) -> Unit,
    onEntryDelete: (LoggedFood) -> Unit,
) {
    val mealName = section.meal.label()
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
                Text(mealName, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.kcal_value, section.totalKcal),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_add_to_meal, mealName))
            }
        }
        if (section.entries.isEmpty()) {
            Text(
                stringResource(R.string.meal_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        } else {
            section.entries.forEach { item ->
                key(item.entry.id) {
                    EntryRow(item, onClick = { onEntryClick(item) }, onDelete = { onEntryDelete(item) })
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 4.dp))
        TextButton(onClick = onCopyPreviousDay, modifier = Modifier.padding(horizontal = 8.dp)) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.copy_yesterday), Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun EntryRow(item: LoggedFood, onClick: () -> Unit, onDelete: () -> Unit) {
    val dismissState = rememberSwipeToDismissBoxState()
    val deleteLabel = stringResource(R.string.cd_delete_entry, item.entry.foodName)
    val editLabel = stringResource(R.string.cd_edit_entry, item.entry.foodName)
    SwipeToDismissBox(
        state = dismissState,
        onDismiss = { onDelete() },
        backgroundContent = {
            val swiping = dismissState.dismissDirection != SwipeToDismissBoxValue.Settled
            Box(
                Modifier
                    .fillMaxSize()
                    .background(if (swiping) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                if (swiping) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        },
    ) {
        ListItem(
            modifier = Modifier
                .clickable(onClickLabel = editLabel, onClick = onClick)
                .semantics {
                    customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
                },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
            headlineContent = { Text(item.entry.foodName) },
            supportingContent = { Text(servingsText(item.entry.servings, item.servingLabel)) },
            trailingContent = {
                Text(stringResource(R.string.kcal_value, item.entry.kcal), style = MaterialTheme.typography.labelLarge)
            },
        )
    }
}
