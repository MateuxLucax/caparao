package dev.mateux.caparao.ui.components

import dev.mateux.caparao.ui.theme.Figure
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.mateux.caparao.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.getValue
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.animationsOff
import dev.mateux.caparao.ui.theme.Spacing
import dev.mateux.caparao.ui.theme.TabularFlex

private val Outer = 18.dp
private val Inner = 5.dp

fun groupedShape(index: Int, count: Int): RoundedCornerShape = when {
    count <= 1 -> RoundedCornerShape(Outer)
    index == 0 -> RoundedCornerShape(Outer, Outer, Inner, Inner)
    index == count - 1 -> RoundedCornerShape(Inner, Inner, Outer, Outer)
    else -> RoundedCornerShape(Inner)
}

@Composable
fun GroupedRows(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
}

@Composable
fun TonalRow(
    modifier: Modifier = Modifier,
    index: Int = 0,
    count: Int = 1,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = groupedShape(index, count)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick) else Modifier)
            .padding(start = Spacing.large, end = Spacing.small, top = Spacing.small, bottom = Spacing.small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        content = content,
    )
}

@Composable
fun StepperRow(
    label: String,
    value: String,
    onLess: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    changed: Boolean = false,
    lessEnabled: Boolean = true,
    moreEnabled: Boolean = true,
    lessModifier: Modifier = Modifier,
    moreModifier: Modifier = Modifier,
    valueModifier: Modifier = Modifier,
    onValueClick: (() -> Unit)? = null,
    valueClickLabel: String? = null,
    index: Int = 0,
    count: Int = 1,
    buttonSize: Dp = 40.dp,
    lessDescription: String? = null,
    moreDescription: String? = null,
) {
    val haptic = LocalHapticFeedback.current
    TonalRow(modifier.padding(vertical = 0.dp), index = index, count = count) {
        Column(Modifier.weight(1f).padding(vertical = Spacing.extraSmall)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        FilledTonalIconButton(
            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onLess() },
            shapes = IconButtonDefaults.shapes(),
            enabled = lessEnabled,
            modifier = lessModifier.size(buttonSize),
        ) { Icon(painterResource(R.drawable.ic_remove), lessDescription ?: stringResource(R.string.adjustment_less, label)) }
        Text(
            value,
            valueModifier
                .widthIn(min = 64.dp)
                .then(if (onValueClick != null) Modifier.clickable(onClickLabel = valueClickLabel, role = Role.Button, onClick = onValueClick) else Modifier)
                .semantics(mergeDescendants = true) { contentDescription = "$label $value" },
            style = MaterialTheme.typography.titleMedium.merge(TabularFlex),
            color = if (changed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        FilledTonalIconButton(
            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onMore() },
            shapes = IconButtonDefaults.shapes(),
            enabled = moreEnabled,
            modifier = moreModifier.size(buttonSize),
        ) { Icon(painterResource(R.drawable.ic_add), moreDescription ?: stringResource(R.string.adjustment_more, label)) }
    }
}

@Composable
fun ValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    index: Int = 0,
    count: Int = 1,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
) {
    TonalRow(modifier, index = index, count = count, onClick = onClick) {
        Text(label, Modifier.weight(1f).padding(vertical = Spacing.small), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.padding(end = Spacing.small), style = MaterialTheme.typography.titleMedium.merge(TabularFlex), color = valueColor, textAlign = TextAlign.End)
    }
}

@Composable
fun RowScope.StatTile(label: String, value: String, modifier: Modifier = Modifier, note: String? = null) {
    Column(
        modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(18.dp))
            .padding(Spacing.large).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(Spacing.tiny),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge.merge(Figure), color = MaterialTheme.colorScheme.primary)
        note?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
fun tonalFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    errorContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    errorIndicatorColor = Color.Transparent,
)

@Composable
fun SegmentedProgress(count: Int, current: Int, modifier: Modifier = Modifier) {
    val still = animationsOff()
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
        repeat(count) { i ->
            val color by animateColorAsState(
                if (i <= current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                Motion.standardOrSnap(still),
                label = "segment",
            )
            Box(Modifier.weight(1f).height(6.dp).background(color, CircleShape))
        }
    }
}
