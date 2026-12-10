/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class HarmonyThemeTest {

    @Test
    fun `light and dark palettes satisfy readability contrast`() {
        val lightBgContrast = contrastRatio(HarmonyLightColors.fontPrimary, HarmonyLightColors.backgroundPrimary)
        val lightCardContrast = contrastRatio(HarmonyLightColors.fontPrimary, HarmonyLightColors.compBackgroundPrimary)
        val lightSecondaryContrast = contrastRatio(HarmonyLightColors.fontSecondary, HarmonyLightColors.compBackgroundPrimary)
        val lightBrandContrast = contrastRatio(HarmonyLightColors.onBrand, HarmonyLightColors.brand)

        assertTrue("Light fontPrimary on backgroundPrimary contrast=$lightBgContrast", lightBgContrast >= 4.5)
        assertTrue("Light fontPrimary on card contrast=$lightCardContrast", lightCardContrast >= 4.5)
        assertTrue("Light fontSecondary on card contrast=$lightSecondaryContrast", lightSecondaryContrast >= 4.5)
        assertTrue("Light onBrand on brand contrast=$lightBrandContrast", lightBrandContrast >= 4.5)

        val darkBgContrast = contrastRatio(HarmonyDarkColors.fontPrimary, HarmonyDarkColors.backgroundPrimary)
        val darkCardContrast = contrastRatio(HarmonyDarkColors.fontPrimary, HarmonyDarkColors.compBackgroundPrimary)
        val darkSecondaryContrast = contrastRatio(HarmonyDarkColors.fontSecondary, HarmonyDarkColors.compBackgroundPrimary)
        val darkBrandContrast = contrastRatio(HarmonyDarkColors.onBrand, HarmonyDarkColors.brand)

        assertTrue("Dark fontPrimary on backgroundPrimary contrast=$darkBgContrast", darkBgContrast >= 4.5)
        assertTrue("Dark fontPrimary on card contrast=$darkCardContrast", darkCardContrast >= 4.5)
        assertTrue("Dark fontSecondary on card contrast=$darkSecondaryContrast", darkSecondaryContrast >= 4.5)
        assertTrue("Dark onBrand on brand contrast=$darkBrandContrast", darkBrandContrast >= 3.0)
    }

    @Test
    fun `shape radii follow strictly monotonic harmony scale`() {
        val shapes = HarmonyShapes()
        val radii = listOf(
            shapes.xsRadius.value,
            shapes.smRadius.value,
            shapes.mdRadius.value,
            shapes.lgRadius.value,
            shapes.xlRadius.value,
            shapes.xxlRadius.value,
            shapes.sheetRadius.value,
        )
        assertEquals(listOf(4f, 8f, 12f, 16f, 20f, 24f, 32f), radii)
        for (i in 0 until radii.lastIndex) {
            assertTrue(radii[i] < radii[i + 1])
        }
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val fg = compositeOver(foreground, background)
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(background)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun compositeOver(fg: Color, bg: Color): Color {
        val a = fg.alpha
        val r = fg.red * a + bg.red * (1f - a)
        val g = fg.green * a + bg.green * (1f - a)
        val b = fg.blue * a + bg.blue * (1f - a)
        return Color(r, g, b, 1f)
    }

    private fun relativeLuminance(color: Color): Double {
        fun linearize(c: Float): Double {
            val v = c.toDouble()
            return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }
}
