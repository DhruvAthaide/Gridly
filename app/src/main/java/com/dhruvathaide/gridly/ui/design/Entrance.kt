package com.dhruvathaide.gridly.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * Runs from [start] to 1 the first time something is shown. A list drops what scrolls away, so that
 * it has played is saved and it comes back finished.
 */
@Composable
fun rememberEntrance(key: Any, start: Float, spec: AnimationSpec<Float>): Animatable<Float, AnimationVector1D> {
    var hasPlayed: Boolean by rememberSaveable(key) { mutableStateOf(false) }
    val progress: Animatable<Float, AnimationVector1D> = remember(key) { Animatable(if (hasPlayed) 1f else start) }
    LaunchedEffect(progress) {
        progress.animateTo(1f, spec)
        hasPlayed = true
    }
    return progress
}
