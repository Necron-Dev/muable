/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.SettingsState
import moe.nec.muable.db.DatabaseCertificate
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyGroupedSection
import moe.nec.muable.ui.components.HarmonyLargeTopBar
import moe.nec.muable.ui.components.HarmonyListRow
import moe.nec.muable.ui.components.HarmonySubpageTopBar
import moe.nec.muable.ui.theme.HarmonyMotion
import moe.nec.muable.ui.theme.HarmonyTheme

enum class SettingsCategory(val titleRes: Int, val icon: ImageVector) {
    GENERAL(R.string.general, Icons.Rounded.Settings),
    AUTHENTICATION(R.string.authentication, Icons.Rounded.VerifiedUser),
    AUDIO(R.string.audio, Icons.Rounded.GraphicEq),
    KEEP_ALIVE(R.string.keep_alive, Icons.Rounded.Shield),
    APPEARANCE(R.string.appearance, Icons.Rounded.Palette),
    ABOUT(R.string.about, Icons.Rounded.Info),
}

@Composable
fun SettingsScreen(
    settingsState: SettingsState,
    settings: Settings,
    certificates: List<DatabaseCertificate>,
    isGeneratingCert: Boolean,
    isExpandedWidth: Boolean,
    initialCategory: SettingsCategory? = null,
    onGenerateCertificate: () -> Unit,
    onImportCertificate: (Uri) -> Unit,
    onExportCertificate: (DatabaseCertificate, Uri) -> Unit,
    onDeleteCertificate: (Long) -> Unit,
    onClearTrustedServers: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HarmonyTheme.colors
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }

    if (isExpandedWidth) {
        val activeCategory = selectedCategory ?: SettingsCategory.GENERAL
        Row(
            modifier = modifier
                .fillMaxSize()
                .background(colors.backgroundPrimary),
        ) {
            Column(
                modifier = Modifier
                    .weight(0.36f)
                    .fillMaxHeight(),
            ) {
                HarmonyLargeTopBar(
                    title = stringResource(R.string.action_settings),
                    isScrolled = false,
                    horizontalPadding = 20.dp,
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    SettingsCategoryCard(
                        selectedCategory = activeCategory,
                        onSelect = { selectedCategory = it },
                    )
                    Spacer(modifier = Modifier.height(HarmonyTheme.spacing.miniVoiceOverlayClearance))
                }
            }
            VerticalDivider(thickness = 0.5.dp, color = colors.divider)
            Column(
                modifier = Modifier
                    .weight(0.64f)
                    .fillMaxHeight(),
            ) {
                HarmonySubpageTopBar(
                    title = stringResource(activeCategory.titleRes),
                    isScrolled = true,
                    horizontalPadding = 24.dp,
                )
                AnimatedContent(
                    targetState = activeCategory,
                    transitionSpec = {
                        val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                        HarmonyMotion.tabTransition(dir)
                    },
                    label = "settingsDetailTransition",
                ) { category ->
                    SettingsCategoryBody(
                        category = category,
                        settingsState = settingsState,
                        settings = settings,
                        certificates = certificates,
                        isGeneratingCert = isGeneratingCert,
                        onGenerateCertificate = onGenerateCertificate,
                        onImportCertificate = onImportCertificate,
                        onExportCertificate = onExportCertificate,
                        onDeleteCertificate = onDeleteCertificate,
                        onClearTrustedServers = onClearTrustedServers,
                    )
                }
            }
        }
    } else {
        BackHandler(enabled = selectedCategory != null) {
            selectedCategory = null
        }

        AnimatedContent(
            targetState = selectedCategory,
            transitionSpec = {
                HarmonyMotion.subpagePushTransition(isForward = targetState != null)
            },
            label = "settingsSubpageTransition",
        ) { current ->
            if (current == null) {
                val scrollState = rememberScrollState()
                Column(
                    modifier = modifier
                        .fillMaxSize()
                        .background(colors.backgroundPrimary),
                ) {
                    HarmonyLargeTopBar(
                        title = stringResource(R.string.action_settings),
                        isScrolled = scrollState.value > 20,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        SettingsCategoryCard(
                            selectedCategory = null,
                            onSelect = { selectedCategory = it },
                        )
                        Spacer(modifier = Modifier.height(HarmonyTheme.spacing.miniVoiceOverlayClearance))
                    }
                }
            } else {
                Column(
                    modifier = modifier
                        .fillMaxSize()
                        .background(colors.backgroundPrimary),
                ) {
                    HarmonySubpageTopBar(
                        title = stringResource(current.titleRes),
                        onBack = { selectedCategory = null },
                        isScrolled = true,
                    )
                    SettingsCategoryBody(
                        category = current,
                        settingsState = settingsState,
                        settings = settings,
                        certificates = certificates,
                        isGeneratingCert = isGeneratingCert,
                        onGenerateCertificate = onGenerateCertificate,
                        onImportCertificate = onImportCertificate,
                        onExportCertificate = onExportCertificate,
                        onDeleteCertificate = onDeleteCertificate,
                        onClearTrustedServers = onClearTrustedServers,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCategoryCard(
    selectedCategory: SettingsCategory?,
    onSelect: (SettingsCategory) -> Unit,
) {
    val colors = HarmonyTheme.colors
    HarmonyGroupedSection {
        SettingsCategory.entries.forEachIndexed { idx, cat ->
            val selected = cat == selectedCategory
            HarmonyListRow(
                title = stringResource(cat.titleRes),
                leadingIcon = cat.icon,
                leadingIconTint = if (selected) colors.onBrand else colors.brand,
                leadingIconBackground = if (selected) colors.brand else colors.brandContainer,
                showChevron = selectedCategory == null,
                onClick = { onSelect(cat) },
            )
            if (idx < SettingsCategory.entries.lastIndex) {
                HarmonyDivider(startIndent = 64.dp)
            }
        }
    }
}

@Composable
private fun SettingsCategoryBody(
    category: SettingsCategory,
    settingsState: SettingsState,
    settings: Settings,
    certificates: List<DatabaseCertificate>,
    isGeneratingCert: Boolean,
    onGenerateCertificate: () -> Unit,
    onImportCertificate: (Uri) -> Unit,
    onExportCertificate: (DatabaseCertificate, Uri) -> Unit,
    onDeleteCertificate: (Long) -> Unit,
    onClearTrustedServers: () -> Unit,
) {
    when (category) {
        SettingsCategory.GENERAL -> GeneralSettingsContent(settingsState, settings)
        SettingsCategory.AUTHENTICATION -> AuthSettingsContent(
            state = settingsState,
            settings = settings,
            certificates = certificates,
            isGeneratingCert = isGeneratingCert,
            onGenerateCertificate = onGenerateCertificate,
            onImportCertificate = onImportCertificate,
            onExportCertificate = onExportCertificate,
            onDeleteCertificate = onDeleteCertificate,
            onClearTrustedServers = onClearTrustedServers,
        )
        SettingsCategory.AUDIO -> AudioSettingsContent(settingsState, settings)
        SettingsCategory.KEEP_ALIVE -> KeepAliveSettingsContent(settingsState, settings)
        SettingsCategory.APPEARANCE -> AppearanceSettingsContent(settingsState, settings)
        SettingsCategory.ABOUT -> AboutSettingsContent()
    }
}
