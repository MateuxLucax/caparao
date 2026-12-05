package dev.mateux.caparao.ui.components

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import dev.mateux.caparao.R
import dev.mateux.caparao.model.BrewLimits

/**
 * Types a grinder number (#568). Grinders with 120 settings would take dozens of taps on − and +. The number opens
 * selected, so typing replaces it.
 */
@Composable
fun GrindInputDialog(current: Int?, onDone: (Int) -> Unit, onDismiss: () -> Unit) {
    val start = current?.toString().orEmpty()
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(start, TextRange(0, start.length))) }
    val value = field.text.toIntOrNull()?.takeIf { it in BrewLimits.GRIND }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.recipe_grind)) },
        text = {
            OutlinedTextField(
                field,
                { next -> field = next.copy(text = next.text.filter(Char::isDigit).take(MAX_DIGITS)) },
                Modifier.focusRequester(focus).testTag("grind-input"),
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineMedium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { value?.let(onDone) }),
            )
        },
        confirmButton = {
            TextButton(onClick = { value?.let(onDone) }, enabled = value != null, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("grind-input-done")) {
                Text(stringResource(R.string.done))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.cancel)) } },
    )
}

private val MAX_DIGITS = BrewLimits.GRIND.last.toString().length
