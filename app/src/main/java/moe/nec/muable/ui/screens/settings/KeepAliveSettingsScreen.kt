/*
 * Copyright (C) 2026 Muable Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeMute
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.SettingsState
import moe.nec.muable.service.KeepAliveManager
import moe.nec.muable.service.RootState
import moe.nec.muable.service.ShizukuState
import moe.nec.muable.ui.components.HarmonyCard
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyGroupedSection
import moe.nec.muable.ui.components.HarmonyListRow
import moe.nec.muable.ui.components.HarmonyTonalButton
import moe.nec.muable.ui.theme.HarmonyTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeepAliveSettingsContent(
    state: SettingsState,
    settings: Settings,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography

    val keepAliveManager = remember(context) { KeepAliveManager.getInstance(context) }
    val runtime by keepAliveManager.status.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner, keepAliveManager) {
        keepAliveManager.refreshStatuses()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                keepAliveManager.refreshStatuses()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val enabledStrategiesCount = listOf(
        state.keepAliveSilentAudio,
        state.keepAliveWakeLock,
        state.keepAliveExcludeRecents,
        state.keepAliveShizuku,
        state.keepAliveRoot,
    ).count { it }

    val shizukuStatusText = when (runtime.shizukuState) {
        ShizukuState.NOT_INSTALLED -> stringResource(R.string.keep_alive_shizuku_status_not_installed)
        ShizukuState.NOT_RUNNING -> stringResource(R.string.keep_alive_shizuku_status_not_running)
        ShizukuState.PERMISSION_REQUIRED -> stringResource(R.string.keep_alive_shizuku_status_perm_required)
        ShizukuState.READY -> {
            val uidLabel = runtime.shizukuUid?.let { uid -> "UID $uid" }
            val result = runtime.shizukuLastResult
            when {
                uidLabel != null && !result.isNullOrBlank() ->
                    stringResource(R.string.keep_alive_shizuku_status_ready_detail, "$uidLabel · $result")
                !result.isNullOrBlank() ->
                    stringResource(R.string.keep_alive_shizuku_status_ready_detail, result)
                else -> stringResource(R.string.keep_alive_shizuku_status_ready)
            }
        }
    }

    val rootStatusText = when (runtime.rootState) {
        RootState.UNKNOWN -> stringResource(R.string.keep_alive_root_status_unknown)
        RootState.GRANTED -> {
            val detail = buildString {
                if (runtime.rootOomGuardRunning) {
                    append("OOM Guard")
                }
                val last = runtime.rootLastResult
                if (!last.isNullOrBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(last)
                }
            }
            if (detail.isNotEmpty()) {
                stringResource(R.string.keep_alive_root_status_granted_detail, detail)
            } else {
                stringResource(R.string.keep_alive_root_status_granted)
            }
        }
        RootState.DENIED -> {
            val suffix = runtime.rootLastResult?.let { " ($it)" }.orEmpty()
            stringResource(R.string.keep_alive_root_status_denied) + suffix
        }
        RootState.UNAVAILABLE -> stringResource(R.string.keep_alive_root_status_unavailable)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HarmonyCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.keep_alive_overview_title),
                        style = typography.titleSmall,
                        color = colors.fontPrimary,
                    )
                    StatusPill(
                        text = stringResource(
                            when {
                                runtime.isSessionActive -> R.string.keep_alive_state_active
                                runtime.isSilentAudioRunning || runtime.isWakeLockHeld ||
                                    runtime.rootOomGuardRunning || (runtime.shizukuState == ShizukuState.READY && state.keepAliveShizuku) ->
                                    R.string.keep_alive_state_guarding
                                else -> R.string.keep_alive_state_standby
                            },
                        ),
                        background = if (
                            runtime.isSessionActive || runtime.isSilentAudioRunning || runtime.isWakeLockHeld ||
                            runtime.rootOomGuardRunning || (runtime.shizukuState == ShizukuState.READY && state.keepAliveShizuku)
                        ) {
                            colors.confirmContainer
                        } else {
                            colors.compBackgroundSecondary
                        },
                        contentColor = if (
                            runtime.isSessionActive || runtime.isSilentAudioRunning || runtime.isWakeLockHeld ||
                            runtime.rootOomGuardRunning || (runtime.shizukuState == ShizukuState.READY && state.keepAliveShizuku)
                        ) {
                            colors.confirm
                        } else {
                            colors.fontSecondary
                        },
                    )
                }

                Text(
                    text = stringResource(R.string.keep_alive_overview_desc, enabledStrategiesCount),
                    style = typography.bodySmall,
                    color = colors.fontSecondary,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusPill(
                        text = stringResource(
                            if (runtime.isBatteryOptimizationIgnored) {
                                R.string.keep_alive_chip_battery_on
                            } else {
                                R.string.keep_alive_chip_battery_off
                            },
                        ),
                        background = if (runtime.isBatteryOptimizationIgnored) colors.confirmContainer else colors.warningContainer,
                        contentColor = if (runtime.isBatteryOptimizationIgnored) colors.confirm else colors.warning,
                    )
                    if (runtime.isSilentAudioRunning) {
                        StatusPill(
                            text = stringResource(R.string.keep_alive_chip_silent_audio),
                            background = colors.confirmContainer,
                            contentColor = colors.confirm,
                        )
                    }
                    if (runtime.isWakeLockHeld) {
                        StatusPill(
                            text = stringResource(R.string.keep_alive_chip_wakelock),
                            background = colors.confirmContainer,
                            contentColor = colors.confirm,
                        )
                    }
                    if (runtime.shizukuState == ShizukuState.READY && state.keepAliveShizuku) {
                        StatusPill(
                            text = stringResource(R.string.keep_alive_chip_shizuku),
                            background = colors.brandContainer,
                            contentColor = colors.brand,
                        )
                    }
                    if (runtime.rootOomGuardRunning) {
                        StatusPill(
                            text = stringResource(R.string.keep_alive_chip_root),
                            background = colors.brandContainer,
                            contentColor = colors.brand,
                        )
                    }
                }

                HarmonyTonalButton(
                    text = stringResource(R.string.keep_alive_refresh_and_apply),
                    icon = Icons.Rounded.Refresh,
                    onClick = {
                        keepAliveManager.refreshStatuses()
                        keepAliveManager.syncWithSettings(applyPrivilegedNow = true)
                        keepAliveManager.ensureKeepAliveServiceRunning(context)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        HarmonyGroupedSection(
            title = stringResource(R.string.keep_alive_section_basic),
            footer = stringResource(R.string.keep_alive_section_basic_footer),
        ) {
            HarmonyListRow(
                title = stringResource(R.string.keep_alive_battery_opt),
                subtitle = stringResource(R.string.keep_alive_battery_opt_sum),
                leadingIcon = Icons.Rounded.BatteryChargingFull,
                leadingIconTint = if (runtime.isBatteryOptimizationIgnored) colors.confirm else colors.warning,
                leadingIconBackground = if (runtime.isBatteryOptimizationIgnored) colors.confirmContainer else colors.warningContainer,
                showChevron = true,
                trailingContent = {
                    StatusPill(
                        text = stringResource(
                            if (runtime.isBatteryOptimizationIgnored) {
                                R.string.keep_alive_enabled_badge
                            } else {
                                R.string.keep_alive_disabled_badge
                            },
                        ),
                        background = if (runtime.isBatteryOptimizationIgnored) colors.confirmContainer else colors.warningContainer,
                        contentColor = if (runtime.isBatteryOptimizationIgnored) colors.confirm else colors.warning,
                    )
                },
                onClick = {
                    runCatching {
                        context.startActivity(KeepAliveManager.createBatteryOptimizationIntent(context))
                    }.recoverCatching {
                        context.startActivity(KeepAliveManager.createBatteryOptimizationFallbackIntent())
                    }
                },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.keep_alive_silent_audio),
                subtitle = stringResource(R.string.keep_alive_silent_audio_sum),
                checked = state.keepAliveSilentAudio,
                onCheckedChange = { enabled ->
                    settings.setKeepAliveSilentAudioEnabled(enabled)
                    keepAliveManager.syncWithSettings(applyPrivilegedNow = false)
                    if (enabled) keepAliveManager.ensureKeepAliveServiceRunning(context)
                },
                leadingIcon = Icons.Rounded.VolumeMute,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.keep_alive_wakelock),
                subtitle = stringResource(R.string.keep_alive_wakelock_sum),
                checked = state.keepAliveWakeLock,
                onCheckedChange = { enabled ->
                    settings.setKeepAliveWakeLockEnabled(enabled)
                    keepAliveManager.syncWithSettings(applyPrivilegedNow = false)
                    if (enabled) keepAliveManager.ensureKeepAliveServiceRunning(context)
                },
                leadingIcon = Icons.Rounded.Bolt,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.keep_alive_exclude_recents),
                subtitle = stringResource(R.string.keep_alive_exclude_recents_sum),
                checked = state.keepAliveExcludeRecents,
                onCheckedChange = { settings.setKeepAliveExcludeRecentsEnabled(it) },
                leadingIcon = Icons.Rounded.VisibilityOff,
            )
        }

        HarmonyGroupedSection(
            title = stringResource(R.string.keep_alive_section_privileged),
            footer = stringResource(R.string.keep_alive_section_privileged_footer),
        ) {
            HarmonySwitchRow(
                title = stringResource(R.string.keep_alive_shizuku),
                subtitle = "${stringResource(R.string.keep_alive_shizuku_sum)}\n$shizukuStatusText",
                checked = state.keepAliveShizuku,
                onCheckedChange = { enabled ->
                    settings.setKeepAliveShizukuEnabled(enabled)
                    if (enabled) {
                        keepAliveManager.ensureKeepAliveServiceRunning(context)
                        when (runtime.shizukuState) {
                            ShizukuState.PERMISSION_REQUIRED -> keepAliveManager.requestShizukuPermission()
                            ShizukuState.READY -> keepAliveManager.applyShizukuKeepAlive()
                            else -> keepAliveManager.refreshStatuses()
                        }
                    } else {
                        keepAliveManager.syncWithSettings(applyPrivilegedNow = false)
                    }
                },
                leadingIcon = Icons.Rounded.AdminPanelSettings,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(
                    if (runtime.shizukuState == ShizukuState.PERMISSION_REQUIRED) {
                        R.string.keep_alive_request_shizuku_perm
                    } else {
                        R.string.keep_alive_apply_shizuku_now
                    },
                ),
                subtitle = shizukuStatusText,
                leadingIcon = Icons.Rounded.Security,
                enabled = runtime.shizukuState == ShizukuState.PERMISSION_REQUIRED ||
                    runtime.shizukuState == ShizukuState.READY,
                showChevron = true,
                onClick = {
                    if (runtime.shizukuState == ShizukuState.PERMISSION_REQUIRED) {
                        keepAliveManager.requestShizukuPermission()
                    } else {
                        keepAliveManager.applyShizukuKeepAlive()
                    }
                },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonySwitchRow(
                title = stringResource(R.string.keep_alive_root),
                subtitle = "${stringResource(R.string.keep_alive_root_sum)}\n$rootStatusText",
                checked = state.keepAliveRoot,
                onCheckedChange = { enabled ->
                    settings.setKeepAliveRootEnabled(enabled)
                    if (enabled) {
                        keepAliveManager.ensureKeepAliveServiceRunning(context)
                        keepAliveManager.applyRootKeepAlive()
                    } else {
                        keepAliveManager.syncWithSettings(applyPrivilegedNow = false)
                    }
                },
                leadingIcon = Icons.Rounded.Terminal,
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.keep_alive_apply_root_now),
                subtitle = rootStatusText,
                leadingIcon = Icons.Rounded.Terminal,
                showChevron = true,
                onClick = { keepAliveManager.applyRootKeepAlive() },
            )
        }

        Spacer(modifier = Modifier.height(HarmonyTheme.spacing.miniVoiceOverlayClearance))
    }
}

@Composable
private fun StatusPill(
    text: String,
    background: Color,
    contentColor: Color,
) {
    Box(
        modifier = Modifier
            .clip(HarmonyTheme.shapes.capsule)
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = HarmonyTheme.typography.captionMedium.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1,
        )
    }
}
