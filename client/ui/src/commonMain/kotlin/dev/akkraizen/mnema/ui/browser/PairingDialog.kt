package dev.akkraizen.mnema.ui.browser

import dev.akkraizen.mnema.ui.components.MnemaDialog
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import org.jetbrains.compose.resources.vectorResource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.browser.PairingRequest
import dev.akkraizen.mnema.presentation.browser.BrowserIntent
import dev.akkraizen.mnema.ui.resources.*
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PairingDialog(request: PairingRequest, onIntent: (BrowserIntent) -> Unit) {
    MnemaDialog(
        onDismissRequest = {},
        icon = { Icon(vectorResource(Res.drawable.ic_public), contentDescription = null) },
        title = { Text(stringResource(Res.string.browser_pair_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(stringResource(Res.string.browser_pair_text, request.name))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    request.code.forEachIndexed { index, digit ->
                        if (index == request.code.length / 2) Spacer(Modifier.width(8.dp))
                        CodeDigit(digit, index)
                    }
                }
                Text(
                    stringResource(Res.string.browser_pair_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { Button(onClick = { onIntent(BrowserIntent.Approve(request.id)) }, shapes = ButtonDefaults.shapes(), elevation = null) { Text(stringResource(Res.string.browser_pair_allow)) } },
        dismissButton = { TextButton(onClick = { onIntent(BrowserIntent.Deny(request.id)) }) { Text(stringResource(Res.string.browser_pair_deny)) } },
    )
}

@Composable
private fun CodeDigit(digit: Char, index: Int) {
    val scale = remember { Animatable(INITIAL_SCALE) }
    LaunchedEffect(Unit) {
        delay(index * DIGIT_DELAY_MILLIS)
        scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 420f))
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
            alpha = ((scale.value - INITIAL_SCALE) / (1f - INITIAL_SCALE)).coerceIn(0f, 1f)
        },
    ) {
        Text(
            digit.toString(),
            style = MaterialTheme.typography.headlineMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

private const val INITIAL_SCALE = 0.4f
private const val DIGIT_DELAY_MILLIS = 60L
