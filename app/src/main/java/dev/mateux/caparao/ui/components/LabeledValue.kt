package dev.mateux.caparao.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun LabeledValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    labelStyle: TextStyle = MaterialTheme.typography.labelMedium,
    valueStyle: TextStyle = MaterialTheme.typography.titleLarge,
    valueColor: Color = Color.Unspecified,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    maxLines: Int = Int.MAX_VALUE,
) {
    Column(modifier, horizontalAlignment = horizontalAlignment) {
        Text(label, style = labelStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = maxLines)
        Text(value, style = valueStyle, color = valueColor, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}
