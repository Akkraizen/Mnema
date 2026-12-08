package dev.akkraizen.mnema.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

@Composable
internal fun Modifier.shake(trigger: Int): Modifier {
    val offset = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            offset.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = SHAKE_MILLIS
                    14f at 60
                    -12f at 130
                    9f at 200
                    -6f at 270
                    3f at 340
                },
            )
        }
    }
    return graphicsLayer { translationX = offset.value * density }
}

private const val SHAKE_MILLIS = 420
