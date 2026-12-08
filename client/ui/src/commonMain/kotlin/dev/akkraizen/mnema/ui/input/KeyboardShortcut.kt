package dev.akkraizen.mnema.ui.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember

@Composable
internal fun KeyboardShortcut(shortcut: Shortcut, enabled: Boolean = true, onTrigger: () -> Unit) {
    val registry = LocalShortcutRegistry.current
    val binding = remember(registry, shortcut) { ShortcutBinding(shortcut, enabled, onTrigger) }
    SideEffect {
        binding.enabled = enabled
        binding.action = onTrigger
    }
    DisposableEffect(registry, binding) {
        registry.add(binding)
        onDispose { registry.remove(binding) }
    }
}
