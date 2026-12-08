package dev.akkraizen.mnema.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

@Composable
internal fun MnemaDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    BasicAlertDialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = AlertDialogDefaults.shape,
            color = AlertDialogDefaults.containerColor,
            tonalElevation = AlertDialogDefaults.TonalElevation,
        ) {
            Column(Modifier.padding(DialogPadding)) {
                icon?.let {
                    Styled(AlertDialogDefaults.iconContentColor, null) {
                        Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp)) { it() }
                    }
                }
                title?.let {
                    Styled(AlertDialogDefaults.titleContentColor, MaterialTheme.typography.headlineSmall) {
                        Box(Modifier.align(if (icon == null) Alignment.Start else Alignment.CenterHorizontally).padding(bottom = 16.dp)) { it() }
                    }
                }
                text?.let {
                    Styled(AlertDialogDefaults.textContentColor, MaterialTheme.typography.bodyMedium) {
                        Box(Modifier.weight(1f, fill = false).align(Alignment.Start).padding(bottom = 24.dp)) { it() }
                    }
                }
                Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}

@Composable
private fun Styled(color: Color, style: TextStyle?, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides color) {
        if (style == null) content() else ProvideTextStyle(style, content)
    }
}

private val DialogPadding = PaddingValues(start = 28.dp, top = 28.dp, end = 28.dp, bottom = 24.dp)
