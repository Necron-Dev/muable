/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 4dp / 8dp HarmonyOS layout spacing grid tokens.
 */
@Immutable
data class HarmonySpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val screenHorizontalCompact: Dp = 16.dp,
    val screenHorizontalExpanded: Dp = 24.dp,
    val cardPadding: Dp = 16.dp,
    val sectionGap: Dp = 12.dp,
    val itemGap: Dp = 8.dp,
    val minTouchTarget: Dp = 48.dp,
    val miniVoiceOverlayClearance: Dp = 104.dp,
)
