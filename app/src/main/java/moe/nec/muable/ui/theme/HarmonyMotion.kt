/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset

/**
 * Motion tokens aligned with HarmonyOS Design curves:
 * - Friction curve (0.2, 0.0, 0.2, 1.0) for crisp deceleration on arrivals
 * - Smooth curve (0.33, 0.0, 0.67, 1.0) for gentle exits and crossfades
 * - Damped springs for interactive press feedback and directional page push/pop
 */
object HarmonyMotion {
    val FrictionEasing = CubicBezierEasing(0.2f, 0.0f, 0.2f, 1.0f)
    val SmoothEasing = CubicBezierEasing(0.33f, 0.0f, 0.67f, 1.0f)

    fun <T> pressSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.72f,
        stiffness = 620f,
    )

    fun <T> standardSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.85f,
        stiffness = 420f,
    )

    fun pageSlideSpec(): SpringSpec<IntOffset> = spring(
        dampingRatio = 0.90f,
        stiffness = 360f,
        visibilityThreshold = IntOffset.VisibilityThreshold,
    )

    fun tabTransition(direction: Int): ContentTransform {
        val dir = if (direction >= 0) 1 else -1
        return (fadeIn(tween(240, easing = FrictionEasing)) +
            slideInHorizontally(tween(260, easing = FrictionEasing)) { full -> dir * (full / 10) } +
            scaleIn(tween(240, easing = FrictionEasing), initialScale = 0.985f)) togetherWith
            (fadeOut(tween(150, easing = SmoothEasing)) +
                slideOutHorizontally(tween(200, easing = SmoothEasing)) { full -> -dir * (full / 14) })
    }

    fun subpagePushTransition(isForward: Boolean): ContentTransform = if (isForward) {
        (slideInHorizontally(pageSlideSpec()) { it } +
            fadeIn(tween(220, easing = FrictionEasing))) togetherWith
            (slideOutHorizontally(pageSlideSpec()) { -it / 4 } +
                fadeOut(tween(180)))
    } else {
        (slideInHorizontally(pageSlideSpec()) { -it / 4 } +
            fadeIn(tween(220, easing = FrictionEasing))) togetherWith
            (slideOutHorizontally(pageSlideSpec()) { it } +
                fadeOut(tween(200)))
    }

    fun paneSwitchTransition(isForward: Boolean): ContentTransform {
        val dir = if (isForward) 1 else -1
        return (slideInHorizontally(tween(260, easing = FrictionEasing)) { dir * (it / 3) } +
            fadeIn(tween(220, easing = FrictionEasing))) togetherWith
            (slideOutHorizontally(tween(200, easing = SmoothEasing)) { -dir * (it / 4) } +
                fadeOut(tween(140)))
    }
}

@Composable
fun Modifier.harmonyPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.965f,
    enabled: Boolean = true,
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = HarmonyMotion.pressSpring(),
        label = "harmonyPressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
