/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.SettingsState
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyGroupedSection
import moe.nec.muable.ui.components.HarmonyListRow
import moe.nec.muable.ui.theme.HarmonyTheme
import java.util.Locale

@Composable
fun AppearanceSettingsContent(
    state: SettingsState,
    settings: Settings,
    modifier: Modifier = Modifier,
) {
    var showThemePicker by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    var pttStepsDraft by remember(state.pttButtonHeight) {
        mutableFloatStateOf((state.pttButtonHeight / 10).coerceIn(15, 100).toFloat())
    }

    val themeLabel = when (state.theme) {
        "forceLight" -> stringResource(R.string.theme_light)
        "forceDark" -> stringResource(R.string.theme_dark)
        else -> stringResource(R.string.theme_system)
    }

    val systemLanguageLabel = stringResource(R.string.language_system)
    val languageCodes = stringArrayResource(R.array.languageValues)
    val languageOptions = remember(systemLanguageLabel, languageCodes) {
        buildList {
            add(PickerOption("system", systemLanguageLabel))
            languageCodes.forEach { code ->
                val locale = Locale.forLanguageTag(code)
                add(PickerOption(code, locale.getDisplayName(locale)))
            }
        }
    }
    val languageLabel = languageOptions.firstOrNull { it.value == state.language }?.label
        ?: stringResource(R.string.language_system)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HarmonyGroupedSection(title = stringResource(R.string.appearance)) {
            HarmonyListRow(
                title = stringResource(R.string.theme),
                valueText = themeLabel,
                leadingIcon = Icons.Rounded.Palette,
                showChevron = true,
                onClick = { showThemePicker = true },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.language),
                valueText = languageLabel,
                leadingIcon = Icons.Rounded.Language,
                showChevron = true,
                onClick = { showLanguagePicker = true },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.pref_show_user_count),
                subtitle = stringResource(R.string.pref_show_user_count_summary),
                checked = state.showUserCount,
                onCheckedChange = { settings.setShowUserCount(it) },
                leadingIcon = Icons.Rounded.Group,
            )
            HarmonyDivider(startIndent = 16.dp)
            HarmonySliderRow(
                title = stringResource(R.string.pttButtonHeight),
                subtitle = stringResource(R.string.pttButtonHeightSum),
                valueText = "${pttStepsDraft.toInt() * 10} dp",
                value = pttStepsDraft,
                valueRange = 15f..100f,
                onValueChange = { pttStepsDraft = it },
                onValueChangeFinished = { settings.setPTTButtonHeight(pttStepsDraft.toInt() * 10) },
            )
        }

        Spacer(modifier = Modifier.height(HarmonyTheme.spacing.miniVoiceOverlayClearance))
    }

    if (showThemePicker) {
        HarmonySingleChoiceSheet(
            title = stringResource(R.string.theme),
            options = listOf(
                PickerOption("system", stringResource(R.string.theme_system)),
                PickerOption("forceLight", stringResource(R.string.theme_light)),
                PickerOption("forceDark", stringResource(R.string.theme_dark)),
            ),
            selectedValue = state.theme,
            onSelect = { settings.setTheme(it) },
            onDismiss = { showThemePicker = false },
        )
    }

    if (showLanguagePicker) {
        HarmonySingleChoiceSheet(
            title = stringResource(R.string.language),
            options = languageOptions,
            selectedValue = state.language,
            onSelect = { settings.setLanguage(it) },
            onDismiss = { showLanguagePicker = false },
        )
    }
}
