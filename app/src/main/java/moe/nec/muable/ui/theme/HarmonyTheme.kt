/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalHarmonyColors = staticCompositionLocalOf { HarmonyLightColors }
val LocalHarmonyTypography = staticCompositionLocalOf { HarmonyTypography() }
val LocalHarmonyShapes = staticCompositionLocalOf { HarmonyShapes() }
val LocalHarmonySpacing = staticCompositionLocalOf { HarmonySpacing() }

object HarmonyTheme {
    val colors: HarmonyColors
        @Composable
        @ReadOnlyComposable
        get() = LocalHarmonyColors.current

    val typography: HarmonyTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalHarmonyTypography.current

    val shapes: HarmonyShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalHarmonyShapes.current

    val spacing: HarmonySpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalHarmonySpacing.current
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun HarmonyTheme(
    themeMode: String = "system",
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        "forceLight" -> false
        "forceDark" -> true
        else -> isSystemInDarkTheme()
    }
    val colors = if (useDark) HarmonyDarkColors else HarmonyLightColors
    val typography = HarmonyTypography()
    val shapes = HarmonyShapes()
    val spacing = HarmonySpacing()

    val materialScheme = if (useDark) {
        darkColorScheme(
            primary = colors.brand,
            onPrimary = colors.onBrand,
            primaryContainer = colors.brandContainer,
            onPrimaryContainer = colors.brand,
            secondary = colors.accentIndigo,
            onSecondary = colors.onBrand,
            background = colors.backgroundPrimary,
            onBackground = colors.fontPrimary,
            surface = colors.compBackgroundPrimary,
            onSurface = colors.fontPrimary,
            surfaceVariant = colors.compBackgroundElevated,
            onSurfaceVariant = colors.fontSecondary,
            outline = colors.divider,
            error = colors.alert,
            onError = colors.onBrand,
            errorContainer = colors.alertContainer,
            onErrorContainer = colors.alert,
            scrim = colors.scrim,
        )
    } else {
        lightColorScheme(
            primary = colors.brand,
            onPrimary = colors.onBrand,
            primaryContainer = colors.brandContainer,
            onPrimaryContainer = colors.brand,
            secondary = colors.accentIndigo,
            onSecondary = colors.onBrand,
            background = colors.backgroundPrimary,
            onBackground = colors.fontPrimary,
            surface = colors.compBackgroundPrimary,
            onSurface = colors.fontPrimary,
            surfaceVariant = colors.backgroundSecondary,
            onSurfaceVariant = colors.fontSecondary,
            outline = colors.divider,
            error = colors.alert,
            onError = colors.onBrand,
            errorContainer = colors.alertContainer,
            onErrorContainer = colors.alert,
            scrim = colors.scrim,
        )
    }

    val materialTypography = Typography(
        displaySmall = typography.displaySmall,
        headlineLarge = typography.titleLarge,
        headlineMedium = typography.titleMedium,
        headlineSmall = typography.titleSmall,
        titleLarge = typography.subtitleLarge,
        titleMedium = typography.subtitleMedium,
        titleSmall = typography.subtitleSmall,
        bodyLarge = typography.bodyLarge,
        bodyMedium = typography.bodyMedium,
        bodySmall = typography.bodySmall,
        labelLarge = typography.captionLarge,
        labelMedium = typography.captionMedium,
        labelSmall = typography.captionMedium,
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !useDark
            insetsController.isAppearanceLightNavigationBars = !useDark
        }
    }

    CompositionLocalProvider(
        LocalHarmonyColors provides colors,
        LocalHarmonyTypography provides typography,
        LocalHarmonyShapes provides shapes,
        LocalHarmonySpacing provides spacing,
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = materialTypography,
            content = content,
        )
    }
}
