package dev.akkraizen.mnema.ui.unlock

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.isCapsLockOn
import androidx.compose.ui.platform.LocalWindowInfo

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun capsLockOn(): Boolean = LocalWindowInfo.current.keyboardModifiers.isCapsLockOn
