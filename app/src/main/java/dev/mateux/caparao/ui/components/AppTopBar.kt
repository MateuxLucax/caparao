package dev.mateux.caparao.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.mateux.caparao.R

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppTopBar(
    title: String?,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    @DrawableRes backIcon: Int = R.drawable.ic_arrow_back,
    @StringRes backLabel: Int = R.string.back,
    announceTitle: Boolean = false,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    actions: @Composable RowScope.() -> Unit = {},
) {
    val titleSlot = @Composable {
        if (title != null) {
            Text(
                title,
                modifier = Modifier.semantics {
                    heading()
                    if (announceTitle) liveRegion = LiveRegionMode.Polite
                },
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        }
    }
    val navigationSlot = @Composable {
        if (onBack != null) {
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = onBack) {
                Icon(painterResource(backIcon), contentDescription = stringResource(backLabel))
            }
        }
    }
    if (subtitle == null) {
        TopAppBar(title = titleSlot, modifier = modifier, navigationIcon = navigationSlot, actions = actions, colors = colors)
    } else {
        TopAppBar(
            title = titleSlot,
            subtitle = { Text(subtitle, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = modifier,
            navigationIcon = navigationSlot,
            actions = actions,
            colors = colors,
        )
    }
}
