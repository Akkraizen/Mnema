package dev.akkraizen.mnema.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

internal fun Modifier.asHeading(): Modifier = semantics { heading() }
