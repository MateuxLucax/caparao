package dev.mateux.caparao.ui.coffees

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.ui.components.wholeGrams
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.ui.components.EmptyState
import dev.mateux.caparao.ui.format.Format
import dev.mateux.caparao.ui.theme.RowTitle
import dev.mateux.caparao.ui.theme.RowDetail
import dev.mateux.caparao.ui.theme.Spacing
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone

/**
 * The Coffees tab (#289, C1 and C2): open bags first, each with what is left, the roast's age and what its brews
 * say; the finished bags sit under a button, collapsed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoffeesScreen(viewModel: CoffeeBagsViewModel, onOpen: (String) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val bags by viewModel.bags.collectAsStateWithLifecycle()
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
                }
                items(open, key = { it.id }) { bag -> BagRow(bag, now) { onOpen(bag.id) } }
                if (finished.isNotEmpty()) {
                    item(key = "finished") {
                        TextButton(onClick = { showFinished = !showFinished }, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.coffees_finished_count, finished.size))
                        }
                    }
                    if (showFinished) items(finished, key = { it.id }) { bag -> BagRow(bag, now) { onOpen(bag.id) } }
                }
            }
        }
        FloatingActionButton(
            onClick = onAdd,
            modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.larger),
        ) { Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.coffee_add)) }
    }
}

@Composable
private fun BagRow(bag: CoffeeBag, now: Long, onClick: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag("coffee-row-${bag.id}"), shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(Spacing.larger), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(
                listOfNotNull(bag.name, bag.roaster).joinToString(" · "),
                style = MaterialTheme.typography.titleMedium.merge(RowTitle),
                color = if (bag.finished) dim else MaterialTheme.colorScheme.onSurface,
            )
            if (bag.finished) {
                Text(stringResource(R.string.coffee_finished), style = MaterialTheme.typography.bodyMedium, color = dim)
            } else {
                Text(
                    stringResource(R.string.coffee_left, wholeGrams(bag.leftGrams, locale), wholeGrams(bag.weightGrams, locale)),
                    style = MaterialTheme.typography.bodyMedium,
                )
                CoffeeBagLevelBar(bag.leftGrams, bag.weightGrams)
            }
            val details = buildList {
                listOfNotNull(bag.region, bag.variety, bag.process).joinToString(" · ").takeIf(String::isNotEmpty)?.let(::add)
                bag.daysSinceRoast(now)?.let { add(pluralStringResource(R.plurals.coffee_roasted_days, it.toInt(), it.toInt())) }
                // No "0 brews": pt-BR counts 0 as one, and a new bag says nothing by having none.
                if (bag.brewCount > 0) add(pluralStringResource(R.plurals.coffee_brew_count, bag.brewCount, bag.brewCount))
                bag.lastBrewedAt?.let { add(stringResource(R.string.coffee_last_brew, Format.dateTime(it, locale))) }
                bag.averageRating?.let { add(stringResource(R.string.coffee_average_rating, Format.ratio(it, locale))) }
            }
            Text(details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium.merge(RowDetail), color = dim)
        }
    }
}


/** Bag grams as the list shows them: whole grams, e.g. "142 of 250 g left". */

/** The roast day as the date picker gives it (UTC midnight). */
internal fun roastDay(millis: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(millis))
