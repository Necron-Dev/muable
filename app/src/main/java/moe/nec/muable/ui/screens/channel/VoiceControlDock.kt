/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.channel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.ui.theme.HarmonyMotion
import moe.nec.muable.ui.theme.HarmonyTheme
import moe.nec.muable.ui.theme.harmonyPressScale
import moe.nec.muable.ui.viewmodel.VoiceUiState

@Composable
fun VoiceControlDock(
    voice: VoiceUiState,
    hidePttButton: Boolean,
    togglePtt: Boolean,
    pttHeightSetting: Int,
    onToggleMute: () -> Unit,
    onToggleDeafen: () -> Unit,
    onPttDown: () -> Unit,
    onPttUp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography
    val haptic = LocalHapticFeedback.current

    val showPtt = !voice.selfMuted &&
        !hidePttButton &&
        voice.inputMethod == Settings.ARRAY_INPUT_METHOD_PTT

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.compBackgroundElevated,
        shape = HarmonyTheme.shapes.xl,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = HarmonyMotion.standardSpring())
                .border(0.6.dp, colors.divider, HarmonyTheme.shapes.xl)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DockIconButton(
                    icon = if (voice.selfMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = stringResource(R.string.mute),
                    containerColor = when {
                        voice.selfMuted -> colors.alertContainer
                        voice.isTalking -> colors.confirm
                        else -> colors.compBackgroundSecondary
                    },
                    contentColor = when {
                        voice.selfMuted -> colors.alert
                        voice.isTalking -> colors.onBrand
                        else -> colors.fontPrimary
                    },
                    onClick = onToggleMute,
                    modifier = Modifier.weight(1f),
                )
                DockIconButton(
                    icon = if (voice.selfDeafened) Icons.Rounded.HeadsetOff else Icons.Rounded.Headset,
                    contentDescription = stringResource(R.string.deafen),
                    containerColor = if (voice.selfDeafened) colors.alertContainer else colors.compBackgroundSecondary,
                    contentColor = if (voice.selfDeafened) colors.alert else colors.fontPrimary,
                    onClick = onToggleDeafen,
                    modifier = Modifier.weight(1f),
                )
            }

            if (showPtt) {
                val buttonHeightDp = (pttHeightSetting / 2.8f).coerceIn(50f, 180f).dp
                var pttPressed by remember { mutableStateOf(false) }
                val bgColor by animateColorAsState(
                    targetValue = if (voice.isTalking || pttPressed) colors.confirm else colors.brand,
                    animationSpec = tween(140),
                    label = "pttBg",
                )
                val pttScale by animateFloatAsState(
                    targetValue = if (pttPressed || voice.isTalking) 0.96f else 1f,
                    animationSpec = HarmonyMotion.pressSpring(),
                    label = "pttScale",
                )

                val pttModifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = pttScale
                        scaleY = pttScale
                    }
                    .height(buttonHeightDp)
                    .clip(HarmonyTheme.shapes.capsule)
                    .background(bgColor)
                    .let { base ->
                        if (togglePtt) {
                            val toggleInteraction = remember { MutableInteractionSource() }
                            base
                                .harmonyPressScale(toggleInteraction, pressedScale = 0.96f)
                                .clickable(
                                    interactionSource = toggleInteraction,
                                    indication = ripple(bounded = true),
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onPttUp() // MumlaService.onTalkKeyUp toggles when togglePtt is true
                                }
                        } else {
                            base.pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    pttPressed = true
                                    try {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPttDown()
                                        waitForUpOrCancellation()
                                    } finally {
                                        pttPressed = false
                                        onPttUp()
                                    }
                                }
                            }
                        }
                    }

                Box(
                    modifier = pttModifier,
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (voice.isTalking) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = colors.onBrand,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.ptt),
                            style = typography.subtitleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.onBrand,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockIconButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = containerColor,
        animationSpec = tween(150),
        label = "dockIconBg",
    )
    val fg by animateColorAsState(
        targetValue = contentColor,
        animationSpec = tween(150),
        label = "dockIconFg",
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .height(46.dp)
            .harmonyPressScale(interactionSource, pressedScale = 0.94f)
            .clip(HarmonyTheme.shapes.capsule)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(24.dp),
        )
    }
}
