/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Monotonically increasing HarmonyOS corner radius tokens reflecting UI elevation hierarchy.
 */
@Immutable
data class HarmonyShapes(
    val xsRadius: Dp = 4.dp,
    val smRadius: Dp = 8.dp,
    val mdRadius: Dp = 12.dp,
    val lgRadius: Dp = 16.dp,
    val xlRadius: Dp = 20.dp,
    val xxlRadius: Dp = 24.dp,
    val sheetRadius: Dp = 32.dp,
) {
    val xs: RoundedCornerShape get() = RoundedCornerShape(xsRadius)
    val sm: RoundedCornerShape get() = RoundedCornerShape(smRadius)
    val md: RoundedCornerShape get() = RoundedCornerShape(mdRadius)
    val lg: RoundedCornerShape get() = RoundedCornerShape(lgRadius)
    val xl: RoundedCornerShape get() = RoundedCornerShape(xlRadius)
    val xxl: RoundedCornerShape get() = RoundedCornerShape(xxlRadius)
    val sheetTop: RoundedCornerShape get() = RoundedCornerShape(topStart = sheetRadius, topEnd = sheetRadius)
    val capsule: RoundedCornerShape get() = RoundedCornerShape(percent = 50)
}
