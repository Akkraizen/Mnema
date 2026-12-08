package dev.akkraizen.mnema.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.ui.motion.fadeThrough

@Composable
internal fun ProgressButton(text: String, busy: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val motion = MaterialTheme.motionScheme
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
        contentPadding = ButtonDefaults.MediumContentPadding,
        modifier = modifier.heightIn(min = ButtonDefaults.MediumContainerHeight),
        elevation = null,
    ) {
        AnimatedContent(targetState = busy, transitionSpec = { fadeThrough(motion) }, label = "progressButton") { working ->
            if (working) {
                LoadingIndicator(Modifier.size(28.dp), color = LocalContentColor.current)
            } else {
                Text(text, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
