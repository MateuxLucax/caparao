package dev.mateux.caparao.ui.coffees

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.ui.components.EmptyState
import dev.mateux.caparao.ui.components.EnergyHeader
import dev.mateux.caparao.ui.components.HugeNumber
import dev.mateux.caparao.ui.components.LiquidLevel
import dev.mateux.caparao.ui.components.TonalRow
import dev.mateux.caparao.ui.components.wholeGrams
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.RowDetail
import dev.mateux.caparao.ui.theme.RowTitle
import dev.mateux.caparao.ui.theme.Spacing
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone

@Composable
fun CoffeesScreen(viewModel: CoffeeBagsViewModel, onOpen: (String) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val bags by viewModel.bags.collectAsStateWithLifecycle()
    val daysLeft by viewModel.daysLeft.collectAsStateWithLifecycle()
    var showFinished by rememberSaveable { mutableStateOf(false) }
    Box(modifier.fillMaxSize()) {
        bags?.let { all ->
            val now = viewModel.now()
            val open = all.filter { !it.finished }
            val finished = all.filter { it.finished }
            LazyColumn(
                Modifier.fillMaxSize().testTag("coffees-list"),
                contentPadding = PaddingValues(start = Spacing.larger, end = Spacing.larger, top = Spacing.medium, bottom = Spacing.fabClearance),
                verticalArrangement = Arrangement.spacedBy(Spacing.medium),
            ) {
                if (all.isEmpty()) {
                    item(key = "empty") { EmptyState(R.drawable.ic_coffee, stringResource(R.string.coffees_empty), Modifier.padding(top = Spacing.section)) }
                } else {
                    item(key = "header") {
                        EnergyHeader(
                            stringResource(R.string.coffees_eyebrow),
                            pluralStringResource(R.plurals.coffees_open, open.size, open.size),
                            Modifier.padding(bottom = Spacing.small).semantics { heading() },
                            titleSize = 28.sp,
                        )
                    }
                }
                items(open, key = { it.id }) { bag -> BagCard(bag, now, daysLeft[bag.id]) { onOpen(bag.id) } }
                if (finished.isNotEmpty()) {
                    item(key = "finished") {
                        TonalRow(
                            Modifier.testTag("coffees-finished"),
                            onClick = { showFinished = !showFinished },
                        ) {
                            Text(stringResource(R.string.coffees_finished_count, finished.size), Modifier.weight(1f).padding(vertical = Spacing.medium), style = MaterialTheme.typography.titleSmall)
                            Icon(
                                painterResource(R.drawable.ic_expand_more),
                                contentDescription = null,
                                Modifier.padding(end = Spacing.small).rotate(if (showFinished) 180f else 0f),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (showFinished) {
                        itemsIndexed(finished, key = { _, bag -> bag.id }) { index, bag ->
                            FinishedRow(bag, index, finished.size) { onOpen(bag.id) }
                        }
                    }
                }
            }
        }
        val description = stringResource(R.string.coffee_add)
        ExtendedFloatingActionButton(
            onClick = onAdd,
            icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
            text = { Text(stringResource(R.string.coffee_add_short)) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.larger).semantics { contentDescription = description },
        )
    }
}

internal const val RUNNING_LOW_DAYS = 3

@Composable
private fun BagCard(bag: CoffeeBag, now: Long, daysLeft: Int?, onClick: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val level = stringResource(R.string.coffee_left, wholeGrams(bag.leftGrams, locale), wholeGrams(bag.weightGrams, locale))
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag("coffee-row-${bag.id}"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Box(Modifier.height(IntrinsicSize.Min)) {
            LiquidLevel(
                (bag.leftGrams / bag.weightGrams).toFloat(),
                Modifier.matchParentSize().testTag("coffee-bag-level").semantics {
                    contentDescription = level
                    progressBarRangeInfo = ProgressBarRangeInfo(bag.leftGrams.toFloat(), 0f..bag.weightGrams.toFloat().coerceAtLeast(1f))
                },
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            )
            Column(Modifier.fillMaxWidth().padding(Spacing.larger), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                Text(
                    listOfNotNull(bag.name, bag.roaster).joinToString(" · "),
                    style = MaterialTheme.typography.titleMedium.merge(RowTitle),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val details = buildList {
                    listOfNotNull(bag.region, bag.variety, bag.process).joinToString(" · ").takeIf(String::isNotEmpty)?.let(::add)
                    bag.daysSinceRoast(now)?.let { add(pluralStringResource(R.plurals.coffee_roasted_days, it.toInt(), it.toInt())) }
                    if (bag.brewCount > 0) add(pluralStringResource(R.plurals.coffee_brew_count, bag.brewCount, bag.brewCount))
                    bag.lastBrewedAt?.let { add(stringResource(R.string.coffee_last_brew, Format.dateTime(it, locale))) }
                }
                if (details.isNotEmpty()) {
                    Text(details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium.merge(RowDetail), color = dim)
                }
                Row(Modifier.padding(top = Spacing.small).clearAndSetSemantics {}, verticalAlignment = Alignment.Bottom) {
                    HugeNumber(wholeGrams(bag.leftGrams, locale), null, size = 44.sp)
                    Text(
                        stringResource(R.string.coffee_of_weight, wholeGrams(bag.weightGrams, locale)),
                        Modifier.padding(start = Spacing.small, bottom = Spacing.small),
                        style = MaterialTheme.typography.bodyMedium,
                        color = dim,
                    )
                }
                val low = daysLeft?.takeIf { it <= RUNNING_LOW_DAYS }
                when {
                    low != null -> Text(
                        if (low == 0) stringResource(R.string.coffee_ends_today) else pluralStringResource(R.plurals.coffee_days_left, low, low),
                        Modifier.testTag("coffee-running-low"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    bag.averageRating != null -> Text(
                        stringResource(R.string.coffee_average_rating, Format.ratio(bag.averageRating, locale)),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun FinishedRow(bag: CoffeeBag, index: Int, count: Int, onClick: () -> Unit) {
    TonalRow(Modifier.testTag("coffee-row-${bag.id}"), index = index, count = count, onClick = onClick) {
        Column(Modifier.weight(1f).padding(vertical = Spacing.medium), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(listOfNotNull(bag.name, bag.roaster).joinToString(" · "), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.coffee_finished), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal fun roastDay(millis: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(millis))
