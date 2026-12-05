package dev.mateux.caparao.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Stepper(
    name: String,
    onLess: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 48.dp,
    lessEnabled: Boolean = true,
    moreEnabled: Boolean = true,
    lessModifier: Modifier = Modifier,
    moreModifier: Modifier = Modifier,
    colors: IconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(),
    value: @Composable () -> Unit,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = onLess, shapes = IconButtonDefaults.shapes(), enabled = lessEnabled, colors = colors, modifier = Modifier.size(buttonSize).then(lessModifier)) {
            Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.adjustment_less, name))
        }
        value()
        FilledTonalIconButton(onClick = onMore, shapes = IconButtonDefaults.shapes(), enabled = moreEnabled, colors = colors, modifier = Modifier.size(buttonSize).then(moreModifier)) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.adjustment_more, name))
        }
    }
}

object StepperDefaults {
    @Composable
    fun onPrimaryContainerColors(): IconButtonColors {
        val colors = MaterialTheme.colorScheme
        return IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
            disabledContainerColor = colors.onPrimaryContainer.copy(alpha = 0.12f),
            disabledContentColor = colors.onPrimaryContainer.copy(alpha = 0.38f),
        )
    }
}
