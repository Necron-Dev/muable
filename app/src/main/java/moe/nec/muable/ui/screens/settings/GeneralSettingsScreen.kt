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
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.ShortText
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.SettingsState
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyGroupedSection
import moe.nec.muable.ui.theme.HarmonyTheme

@Composable
fun GeneralSettingsContent(
    state: SettingsState,
    settings: Settings,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HarmonyGroupedSection(title = stringResource(R.string.chatNotifications)) {
            HarmonySwitchRow(
                title = stringResource(R.string.chatNotifications),
                subtitle = stringResource(R.string.chatNotificationsSum),
                checked = state.chatNotify,
                onCheckedChange = { settings.setChatNotifyEnabled(it) },
                leadingIcon = Icons.Rounded.Notifications,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.useTts),
                subtitle = stringResource(R.string.useTtsSum),
                checked = state.useTts,
                onCheckedChange = { settings.setTextToSpeechEnabled(it) },
                leadingIcon = Icons.Rounded.RecordVoiceOver,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.shortTtsMessages),
                subtitle = stringResource(R.string.shortTtsMessagesSum),
                checked = state.shortTtsMessages,
                onCheckedChange = { settings.setShortTextToSpeechMessagesEnabled(it) },
                leadingIcon = Icons.Rounded.ShortText,
                enabled = state.useTts,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.loadImages),
                subtitle = stringResource(R.string.loadImagesSum),
                checked = state.loadExternalImages,
                onCheckedChange = { settings.setLoadExternalImages(it) },
                leadingIcon = Icons.Rounded.Image,
            )
        }

        HarmonyGroupedSection(title = stringResource(R.string.general)) {
            HarmonySwitchRow(
                title = stringResource(R.string.stay_awake),
                subtitle = stringResource(R.string.stay_awake_sum),
                checked = state.stayAwake,
                onCheckedChange = { settings.setStayAwake(it) },
                leadingIcon = Icons.Rounded.BrightnessHigh,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.autoReconnect),
                subtitle = stringResource(R.string.autoReconnectSum),
                checked = state.autoReconnect,
                onCheckedChange = { settings.setAutoReconnectEnabled(it) },
                leadingIcon = Icons.Rounded.Autorenew,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.forceTcp),
                subtitle = stringResource(R.string.forceTcpSum),
                checked = state.forceTcp,
                onCheckedChange = { settings.setTcpForced(it) },
                leadingIcon = Icons.Rounded.SwapHoriz,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.useTor),
                subtitle = stringResource(R.string.useTorSum),
                checked = state.useTor,
                onCheckedChange = { settings.setTorEnabled(it) },
                leadingIcon = Icons.Rounded.Security,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.pref_start_up_in_pinned_mode),
                subtitle = stringResource(R.string.pref_start_upIn_pinned_mode_sum),
                checked = state.startUpInPinnedMode,
                onCheckedChange = { settings.setStartUpInPinnedMode(it) },
                leadingIcon = Icons.Rounded.PushPin,
            )
        }

        Spacer(modifier = Modifier.height(HarmonyTheme.spacing.miniVoiceOverlayClearance))
    }
}
