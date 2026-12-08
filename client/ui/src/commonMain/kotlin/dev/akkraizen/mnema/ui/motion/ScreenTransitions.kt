package dev.akkraizen.mnema.ui.motion

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MotionScheme

internal fun screenTransition(motion: MotionScheme, forward: Boolean): ContentTransform {
    val direction = if (forward) 1 else -1
    val enter = slideInHorizontally(motion.defaultSpatialSpec()) { width -> direction * width / 5 } +
        fadeIn(motion.defaultEffectsSpec())
    val exit = slideOutHorizontally(motion.fastSpatialSpec()) { width -> -direction * width / 8 } +
        fadeOut(motion.fastEffectsSpec())
    return (enter togetherWith exit).apply { targetContentZIndex = if (forward) 1f else -1f }
}

internal fun gateTransition(motion: MotionScheme): ContentTransform {
    val enter = fadeIn(motion.slowEffectsSpec()) + scaleIn(motion.slowSpatialSpec(), initialScale = 0.92f)
    val exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 1.04f)
    return enter togetherWith exit
}

internal fun fadeThrough(motion: MotionScheme): ContentTransform =
    fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
