package dev.mateux.caparao.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.R
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.ui.components.NotesForm
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.animationsOff

@Composable
fun BrewNotesFields(form: NotesForm, bags: List<CoffeeBag>, onChange: (NotesForm) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        OutlinedTextField(
            form.coffee, { onChange(form.withCoffee(it.take(80), bags)) }, Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.brew_coffee)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            shape = MaterialTheme.shapes.medium,
        )
        val others = bags.filter { it.id != form.bagId }
        if (others.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                others.forEach { bag ->
                    FilledTonalButton(
                        onClick = { onChange(form.withBag(bag)) },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = ButtonDefaults.ExtraSmallContainerHeight),
                        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.ExtraSmallContainerHeight),
                    ) { Text(bag.name) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            OutlinedTextField(
                form.grind, { onChange(form.copy(grind = it.take(40))) }, Modifier.weight(1f),
                label = { Text(stringResource(R.string.recipe_grind)) }, singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                form.temp, { onChange(form.copy(temp = it.filter(Char::isDigit).take(3))) }, Modifier.weight(1f),
                label = { Text(stringResource(R.string.recipe_temp), maxLines = 1) }, singleLine = true,
                suffix = { Text(stringResource(R.string.unit_celsius)) }, isError = !form.valid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = MaterialTheme.shapes.medium,
            )
        }
    }
}

@Composable
fun BrewRating(rating: Int?, onRate: (Int?) -> Unit) {
    val still = animationsOff()
    val haptic = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
    Text(stringResource(R.string.brew_rating), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        (1..5).forEach { star ->
            val filled = rating != null && star <= rating
            val pop = remember { Animatable(1f) }
            val shown = remember { mutableStateOf(filled) }
            LaunchedEffect(filled) {
                if (shown.value != filled) {
                    shown.value = filled
                    if (!still) {
                        pop.snapTo(0.8f)
                        pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                    }
                }
            }
            IconButton(shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp), onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onRate(if (rating == star) null else star)
            }) {
                Icon(
                    painterResource(if (filled) R.drawable.ic_star else R.drawable.ic_star_outline),
                    contentDescription = stringResource(R.string.rating_stars, star),
                    modifier = Modifier.size(40.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
    }
}
