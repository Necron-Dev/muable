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
import androidx.compose.ui.graphics.Color

/**
 * Color tokens aligned with Huawei HarmonyOS Design Language (Cosmic Blue + Snow Gray / OLED Black).
 */
@Immutable
data class HarmonyColors(
    val isDark: Boolean,
    val backgroundPrimary: Color,
    val backgroundSecondary: Color,
    val compBackgroundPrimary: Color,
    val compBackgroundElevated: Color,
    val compBackgroundSecondary: Color,
    val compBackgroundTertiary: Color,
    val brand: Color,
    val brandPressed: Color,
    val brandContainer: Color,
    val onBrand: Color,
    val fontPrimary: Color,
    val fontSecondary: Color,
    val fontTertiary: Color,
    val fontFourth: Color,
    val divider: Color,
    val scrim: Color,
    val confirm: Color,
    val confirmContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val alert: Color,
    val alertContainer: Color,
    val accentIndigo: Color,
    val accentIndigoContainer: Color,
    val frostedBar: Color,
)

val HarmonyLightColors = HarmonyColors(
    isDark = false,
    backgroundPrimary = Color(0xFFF1F3F5),
    backgroundSecondary = Color(0xFFE5E7EA),
    compBackgroundPrimary = Color(0xFFFFFFFF),
    compBackgroundElevated = Color(0xFFFFFFFF),
    compBackgroundSecondary = Color(0x0D000000),
    compBackgroundTertiary = Color(0x14000000),
    brand = Color(0xFF0A59F7),
    brandPressed = Color(0xFF0046D5),
    brandContainer = Color(0x1A0A59F7),
    onBrand = Color(0xFFFFFFFF),
    fontPrimary = Color(0xE6000000),
    fontSecondary = Color(0x99000000),
    fontTertiary = Color(0x66000000),
    fontFourth = Color(0x33000000),
    divider = Color(0x0D000000),
    scrim = Color(0x33000000),
    confirm = Color(0xFF64BB5C),
    confirmContainer = Color(0x1F64BB5C),
    warning = Color(0xFFED6F21),
    warningContainer = Color(0x1FED6F21),
    alert = Color(0xFFE84026),
    alertContainer = Color(0x1AE84026),
    accentIndigo = Color(0xFF564AF7),
    accentIndigoContainer = Color(0x1A564AF7),
    frostedBar = Color(0xECF1F3F5),
)

val HarmonyDarkColors = HarmonyColors(
    isDark = true,
    backgroundPrimary = Color(0xFF000000),
    backgroundSecondary = Color(0xFF121315),
    compBackgroundPrimary = Color(0xFF191A1C),
    compBackgroundElevated = Color(0xFF232426),
    compBackgroundSecondary = Color(0x14FFFFFF),
    compBackgroundTertiary = Color(0x1FFFFFFF),
    brand = Color(0xFF317AF7),
    brandPressed = Color(0xFF5291FF),
    brandContainer = Color(0x26317AF7),
    onBrand = Color(0xFFFFFFFF),
    fontPrimary = Color(0xE6FFFFFF),
    fontSecondary = Color(0x99FFFFFF),
    fontTertiary = Color(0x66FFFFFF),
    fontFourth = Color(0x33FFFFFF),
    divider = Color(0x14FFFFFF),
    scrim = Color(0x66000000),
    confirm = Color(0xFF5BA854),
    confirmContainer = Color(0x245BA854),
    warning = Color(0xFFE87A35),
    warningContainer = Color(0x24E87A35),
    alert = Color(0xFFD94838),
    alertContainer = Color(0x26D94838),
    accentIndigo = Color(0xFF6D62FA),
    accentIndigoContainer = Color(0x266D62FA),
    frostedBar = Color(0xEB101113),
)
