package dev.akkraizen.mnema.ui.components

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun MessageEffect(key: Any?, text: String?, snackbar: SnackbarHostState, onShown: () -> Unit) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(key) {
        if (text != null) {
            scope.launch { snackbar.showSnackbar(text) }
            onShown()
        }
    }
}
