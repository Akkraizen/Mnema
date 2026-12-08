package dev.akkraizen.mnema.ui.items

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.presentation.items.ClipboardHold
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import kotlin.math.ceil

@Composable
internal fun ClipboardCountdown(hold: ClipboardHold, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val remaining = remember(hold.copy) { Animatable(1f) }
    LaunchedEffect(hold.copy) {
        remaining.snapTo(1f)
        remaining.animateTo(0f, tween(hold.clearAfterMillis.toInt(), easing = LinearEasing))
    }
    val seconds = ceil(remaining.value * hold.clearAfterMillis / MILLIS_PER_SECOND).toInt()
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shadowElevation = 6.dp,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(vectorResource(Res.drawable.ic_content_copy), contentDescription = null)
                Text(stringResource(Res.string.clipboard_clears_in, seconds), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onClear) { Text(stringResource(Res.string.clipboard_clear_now), color = MaterialTheme.colorScheme.inversePrimary) }
            }
            LinearWavyProgressIndicator(
                progress = { remaining.value },
                color = MaterialTheme.colorScheme.inversePrimary,
                trackColor = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = TRACK_ALPHA),
                modifier = Modifier.width(260.dp).padding(end = 8.dp),
            )
        }
    }
}

private const val MILLIS_PER_SECOND = 1000f
private const val TRACK_ALPHA = 0.24f
