package com.ecity.calorietracker.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ecity.calorietracker.R
import com.ecity.calorietracker.domain.progress.ProgressSummary
import com.ecity.calorietracker.ui.common.RecalcOfferDialog
import com.ecity.calorietracker.ui.common.WeightInputDialog
import com.ecity.calorietracker.ui.common.formatNumber
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnModel
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.decoration.HorizontalLine
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.TextStyle
import kotlin.math.abs

/** Chart extras: x-axis labels and the target value for the horizontal line. */
private val LabelsKey = ExtraStore.Key<List<String>>()
private val TargetKey = ExtraStore.Key<Double>()
private val WeightLabelsKey = ExtraStore.Key<List<String>>()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(viewModel: ProgressViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            val message = when (event) {
                ProgressEvent.WeightLogged -> context.getString(R.string.weight_logged)
                is ProgressEvent.TargetUpdated -> context.getString(R.string.target_updated, event.targetKcal)
            }
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { TopAppBar(title = { Text(stringResource(R.string.progress_title)) }) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ProgressRange.entries.forEachIndexed { index, range ->
                    SegmentedButton(
                        selected = state.range == range,
                        onClick = { viewModel.onRangeSelected(range) },
                        shape = SegmentedButtonDefaults.itemShape(index, ProgressRange.entries.size),
                        label = {
                            Text(stringResource(if (range == ProgressRange.WEEK) R.string.range_7_days else R.string.range_30_days))
                        },
                    )
                }
            }
            val summary = state.summary ?: return@Column
            ProvideVicoTheme(rememberM3VicoTheme()) {
                IntakeCard(summary, state.range)
                WeightCard(summary, state.range, onLogWeight = viewModel::openWeightDialog)
            }
        }
    }

    if (state.isWeightDialogOpen) {
        WeightInputDialog(
            text = state.weightText,
            isError = state.weightError,
            onTextChange = viewModel::onWeightTextChange,
            onConfirm = viewModel::confirmWeight,
            onDismiss = viewModel::dismissWeightDialog,
        )
    }
    val offer = state.recalcOfferKg
    val profileWeight = state.profileWeightKg
    if (offer != null && profileWeight != null) {
        RecalcOfferDialog(offer, profileWeight, viewModel::acceptRecalcOffer, viewModel::declineRecalcOffer)
    }
}

@Composable
private fun SectionTitle(res: Int) {
    Text(stringResource(res), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
}

@Composable
private fun IntakeCard(summary: ProgressSummary, range: ProgressRange) {
    val data = remember(summary, range) { ProgressChartData.intake(summary, range) }
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(data) {
        producer.runTransaction {
            columnModel { series(data.values) }
            extras {
                it[LabelsKey] = data.labels
                it[TargetKey] = data.targetKcal.toDouble()
            }
        }
    }
    val primary = MaterialTheme.colorScheme.primary
    val targetColor = MaterialTheme.colorScheme.tertiary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val targetLabel = stringResource(R.string.target_line_label, data.targetKcal)
    val targetLine = HorizontalLine(
        y = { it[TargetKey] },
        line = rememberLineComponent(Fill(targetColor), thickness = 2.dp),
        labelComponent = rememberTextComponent(style = TextStyle(color = targetColor, fontSize = MaterialTheme.typography.labelSmall.fontSize)),
        label = { targetLabel },
    )
    val chartDescription = stringResource(
        R.string.chart_intake_description,
        range.days,
        summary.targetKcal,
        summary.loggedDays.joinToString { "${it.date}: ${it.kcal}" },
    )

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(R.string.section_intake)
            if (summary.loggedDays.isEmpty()) {
                Text(stringResource(R.string.intake_empty), color = labelColor, style = MaterialTheme.typography.bodyMedium)
            }
            CartesianChartHost(
                chart = rememberCartesianChart(
                    rememberColumnCartesianLayer(
                        columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                            rememberLineComponent(Fill(primary), thickness = if (range == ProgressRange.WEEK) 20.dp else 6.dp),
                        ),
                        rangeProvider = remember(data.maxY) { CartesianLayerRangeProvider.fixed(minY = 0.0, maxY = data.maxY) },
                    ),
                    startAxis = VerticalAxis.rememberStart(
                        valueFormatter = remember { CartesianValueFormatter.decimal(decimalCount = 0) },
                    ),
                    bottomAxis = HorizontalAxis.rememberBottom(
                        valueFormatter = remember {
                            CartesianValueFormatter { context, x, _ ->
                                context.model.extraStore[LabelsKey].getOrElse(x.toInt()) { "" }
                            }
                        },
                        itemPlacer = remember(data.labelSpacing) {
                            HorizontalAxis.ItemPlacer.aligned(spacing = { data.labelSpacing })
                        },
                    ),
                    decorations = listOf(targetLine),
                ),
                modelProducer = producer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clearAndSetSemantics { contentDescription = chartDescription },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Stat(
                    label = stringResource(R.string.stat_average),
                    value = summary.averageKcal?.let { stringResource(R.string.stat_average_value, it) }
                        ?: stringResource(R.string.stat_none),
                    modifier = Modifier.weight(1f),
                )
                Stat(
                    label = stringResource(R.string.stat_on_target),
                    value = stringResource(R.string.stat_on_target_value, summary.daysOnTarget, summary.loggedDays.size),
                    modifier = Modifier.weight(1f),
                )
            }
            Text(stringResource(R.string.stat_on_target_hint), style = MaterialTheme.typography.bodySmall, color = labelColor)
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun WeightCard(summary: ProgressSummary, range: ProgressRange, onLogWeight: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(R.string.section_weight_trend)
            val latest = summary.latestWeight
            when {
                latest == null -> Text(stringResource(R.string.weight_empty), color = muted)
                else -> {
                    Text(stringResource(R.string.weight_latest, formatNumber(latest.weightKg)), style = MaterialTheme.typography.titleMedium)
                    val change = summary.weightChangeKg
                    if (change == null) {
                        Text(stringResource(R.string.weight_need_two), color = muted, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        val signed = (if (change > 0) "+" else if (change < 0) "−" else "") + formatNumber(abs(change))
                        Text(stringResource(R.string.weight_change, signed), color = muted, style = MaterialTheme.typography.bodyMedium)
                        WeightChart(summary, range)
                    }
                }
            }
            Button(onClick = onLogWeight, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.log_weight))
            }
        }
    }
}

@Composable
private fun WeightChart(summary: ProgressSummary, range: ProgressRange) {
    val data = remember(summary, range) { ProgressChartData.weight(summary, range) } ?: return
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(data) {
        producer.runTransaction {
            lineModel { series(x = data.x, y = data.y) }
            extras { it[WeightLabelsKey] = data.labels }
        }
    }
    val lineColor = MaterialTheme.colorScheme.secondary
    val description = stringResource(
        R.string.chart_weight_description,
        summary.weights.size,
        summary.weights.joinToString { "${it.date}: ${formatNumber(it.weightKg)} kg" },
    )
    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberLineCartesianLayer(
                lineProvider = LineCartesianLayer.LineProvider.series(
                    LineCartesianLayer.rememberLine(
                        fill = remember(lineColor) { LineCartesianLayer.LineFill.single(Fill(lineColor)) },
                        pointProvider = LineCartesianLayer.PointProvider.single(
                            LineCartesianLayer.Point(rememberShapeComponent(Fill(lineColor), CircleShape), 8.dp),
                        ),
                    ),
                ),
                rangeProvider = remember(data.maxX, data.minY, data.maxY) {
                    CartesianLayerRangeProvider.fixed(minX = 0.0, maxX = data.maxX, minY = data.minY, maxY = data.maxY)
                },
            ),
            startAxis = VerticalAxis.rememberStart(
                valueFormatter = remember { CartesianValueFormatter.decimal(decimalCount = 1) },
            ),
            bottomAxis = HorizontalAxis.rememberBottom(
                valueFormatter = remember {
                    CartesianValueFormatter { context, x, _ ->
                        context.model.extraStore[WeightLabelsKey].getOrElse(x.toInt()) { "" }
                    }
                },
                itemPlacer = remember(data.labelSpacing) {
                    HorizontalAxis.ItemPlacer.aligned(spacing = { data.labelSpacing })
                },
            ),
        ),
        modelProducer = producer,
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clearAndSetSemantics { contentDescription = description },
    )
}
