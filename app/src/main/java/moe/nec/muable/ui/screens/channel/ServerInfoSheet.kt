/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.channel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import moe.nec.muable.R
import moe.nec.muable.ui.components.HarmonyBottomSheet
import moe.nec.muable.ui.components.HarmonyCard
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyGroupedSection
import moe.nec.muable.ui.components.HarmonyListRow
import moe.nec.muable.ui.theme.HarmonyTheme
import moe.nec.muable.ui.viewmodel.ServerInfoSnapshot
import moe.nec.muable.util.HtmlUtils

@Composable
fun ServerInfoSheet(
    serverName: String,
    info: ServerInfoSnapshot?,
    onStartPolling: () -> Unit,
    onStopPolling: () -> Unit,
    onDismiss: () -> Unit,
) {
    DisposableEffect(Unit) {
        onStartPolling()
        onDispose { onStopPolling() }
    }

    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography

    HarmonyBottomSheet(
        title = stringResource(R.string.information),
        subtitle = serverName,
        onDismiss = onDismiss,
    ) {
        if (info == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = colors.brand)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HarmonyGroupedSection(title = stringResource(R.string.control_channel)) {
                    HarmonyListRow(
                        title = stringResource(R.string.server_info_protocol, info.release),
                        subtitle = stringResource(R.string.server_info_version, info.osName, info.osVersion),
                        leadingIcon = Icons.Rounded.Lock,
                    )
                    HarmonyDivider(startIndent = 64.dp)
                    HarmonyListRow(
                        title = stringResource(R.string.server_info_host, info.host, info.port),
                        subtitle = stringResource(R.string.tcp_encryption_mode),
                        valueText = stringResource(R.string.server_info_latency, info.tcpLatencyMs),
                        leadingIcon = Icons.Rounded.NetworkCheck,
                    )
                }

                HarmonyGroupedSection(title = stringResource(R.string.voice_channel)) {
                    HarmonyListRow(
                        title = stringResource(R.string.server_info_codec, info.codecName),
                        subtitle = stringResource(R.string.udp_encryption_mode),
                        valueText = stringResource(R.string.server_info_latency, info.udpLatencyMs),
                        leadingIcon = Icons.Rounded.GraphicEq,
                    )
                    HarmonyDivider(startIndent = 64.dp)
                    HarmonyListRow(
                        title = stringResource(R.string.audio_bandwidth),
                        subtitle = stringResource(R.string.server_info_max_bandwidth, info.maxBandwidthKbps),
                        valueText = stringResource(R.string.server_info_current_bandwidth, info.currentBandwidthKbps),
                        leadingIcon = Icons.Rounded.Speed,
                    )
                }

                val welcome = info.welcomeText?.let { HtmlUtils.stripHtml(it) }.orEmpty()
                if (welcome.isNotBlank()) {
                    HarmonyGroupedSection(title = stringResource(R.string.description)) {
                        Text(
                            text = welcome,
                            style = typography.bodyMedium,
                            color = colors.fontPrimary,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
