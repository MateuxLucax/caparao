package dev.mateux.caparao.ui.components

import androidx.compose.foundation.background
import androidx.annotation.DrawableRes
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import dev.mateux.caparao.R
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.mateux.caparao.ui.theme.flex
import dev.mateux.caparao.ui.theme.accentScheme
import dev.mateux.caparao.ui.theme.palette
import dev.mateux.caparao.ui.theme.colorScheme
import dev.mateux.caparao.ui.theme.energyHues
import dev.mateux.caparao.model.BrewMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.foundation.isSystemInDarkTheme

@Composable
fun CookieBadge(
    text: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    container: Color = accentScheme().primaryContainer,
    content: Color = accentScheme().onPrimaryContainer,
    turns: () -> Float = { 0f },
    textSize: TextUnit = (size.value * 0.24f).sp,
) {
    Box(modifier.size(size).semantics(mergeDescendants = true) {}, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { rotationZ = turns() * 360f }
                .background(container, MaterialShapes.Cookie9Sided.toShape()),
        )
        Text(text, style = flex(650).copy(fontSize = textSize), color = content, maxLines = 1)
    }
}

@Composable
fun CookieShape(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Box(modifier.background(color, MaterialShapes.Cookie9Sided.toShape()))
}

@Composable
fun EnergyHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    status: String? = null,
    titleSize: TextUnit = 22.sp,
    trailing: @Composable () -> Unit = {},
) {
    Row(modifier, verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                eyebrowText(eyebrow, status, MaterialTheme.colorScheme.primary),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Normal),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                title,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = titleSize, lineHeight = titleSize * 1.15f, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.015).em),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        trailing()
    }
}

private fun eyebrowText(eyebrow: String, status: String?, accent: Color): AnnotatedString = buildAnnotatedString {
    append(eyebrow)
    if (status != null) {
        append(" · ")
        withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) { append(status) }
    }
}

@Composable
fun HugeNumber(
    value: String,
    unit: String?,
    modifier: Modifier = Modifier,
    size: TextUnit = 64.sp,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Text(
        buildAnnotatedString {
            append(value)
            if (unit != null) {
                withStyle(SpanStyle(fontSize = size * 0.27f, letterSpacing = 0.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                    append(" ")
                    append(unit)
                }
            }
        },
        modifier,
        style = flex(500).merge(TextStyle(fontSize = size, lineHeight = size * 0.95f, letterSpacing = (-0.04).em)),
        color = color,
        maxLines = 1,
    )
}

@Composable
fun Subline(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.padding(top = 2.dp),
        style = MaterialTheme.typography.bodyMedium.merge(TextStyle(fontFeatureSettings = "tnum")),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun ModeBadge(mode: BrewMode, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val scheme = colorScheme(mode.palette(), isSystemInDarkTheme())
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        CookieShape(Modifier.matchParentSize(), scheme.primaryContainer)
        Icon(
            painterResource(mode.icon),
            contentDescription = stringResource(mode.label),
            modifier = Modifier.size(size * 0.55f),
            tint = scheme.onPrimaryContainer,
        )
    }
}

@Composable
fun ModeArt(mode: BrewMode?, modifier: Modifier = Modifier, size: Dp = 96.dp, @DrawableRes icon: Int = mode?.icon ?: R.drawable.ic_mode_manual) {
    val scheme = colorScheme(mode.palette(), isSystemInDarkTheme())
    val hues = energyHues(mode.palette(), isSystemInDarkTheme())
    val clock = rememberSurfaceClock()
    val blend = if (isSystemInDarkTheme()) BlendMode.Screen else BlendMode.Multiply
    Box(modifier.size(size).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        Box(
            Modifier.size(size * 0.74f).align(Alignment.Center)
                .graphicsLayer {
                    translationX = -size.toPx() * 0.1f + sin(clock.floatValue * 0.6f) * size.toPx() * 0.03f
                    translationY = -size.toPx() * 0.08f
                }
                .drawBehind { drawCircle(scheme.primary.copy(alpha = 0.55f), blendMode = blend) },
        )
        Box(
            Modifier.size(size * 0.74f).align(Alignment.Center)
                .graphicsLayer {
                    translationX = size.toPx() * 0.1f
                    translationY = size.toPx() * 0.08f + cos(clock.floatValue * 0.5f) * size.toPx() * 0.03f
                }
                .background(hues.second.copy(alpha = 0.6f), MaterialShapes.Cookie9Sided.toShape()),
        )
        Icon(painterResource(icon), null, Modifier.size(size * 0.4f).align(Alignment.Center), tint = scheme.onSurface)
    }
}
