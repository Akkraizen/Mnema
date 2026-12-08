package dev.akkraizen.mnema.ui.components

import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

@Composable
internal fun segmentShapes(index: Int, count: Int): ListItemShapes =
    if (count == 1) ListItemDefaults.shapes(shape = MaterialTheme.shapes.large) else ListItemDefaults.segmentedShapes(index, count)
