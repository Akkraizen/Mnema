package dev.akkraizen.mnema.ui.items

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun TotpRing(secondsRemaining: Int, periodSeconds: Int, modifier: Modifier = Modifier) {
    val period = periodSeconds.coerceAtLeast(1).toFloat()
    val fraction = remember { Animatable(secondsRemaining / period) }
    LaunchedEffect(secondsRemaining, periodSeconds) {
        val start = secondsRemaining / period
        if (start > fraction.value + 0.01f) fraction.snapTo(start)
        fraction.animateTo((secondsRemaining - 1).coerceAtLeast(0) / period, tween(TICK_MILLIS, easing = LinearEasing))
    }
    val urgent = secondsRemaining <= URGENT_SECONDS
    val color by animateColorAsState(
        targetValue = if (urgent) MaterialTheme.colorScheme.error else LocalContentColor.current,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "totpRing",
    )
    Box(modifier.size(56.dp), contentAlignment = Alignment.Center) {
        CircularWavyProgressIndicator(
            progress = { fraction.value },
            modifier = Modifier.size(56.dp),
            color = color,
            trackColor = color.copy(alpha = 0.16f),
        )
        Text(secondsRemaining.toString(), style = MaterialTheme.typography.titleMediumEmphasized, color = color)
    }
}

private const val TICK_MILLIS = 1000
private const val URGENT_SECONDS = 5
