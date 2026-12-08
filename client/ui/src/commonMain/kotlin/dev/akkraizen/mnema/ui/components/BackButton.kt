package dev.akkraizen.mnema.ui.components

import androidx.compose.runtime.Composable
import dev.akkraizen.mnema.ui.resources.Res
import dev.akkraizen.mnema.ui.resources.back
import dev.akkraizen.mnema.ui.resources.ic_arrow_back
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun BackButton(onBack: () -> Unit) {
    IconAction(Res.drawable.ic_arrow_back, stringResource(Res.string.back), onBack)
}
