/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.nec.muable.ui.theme.HarmonyMotion
import moe.nec.muable.ui.theme.HarmonyTheme
import moe.nec.muable.ui.theme.harmonyPressScale

data class HarmonyNavDestination(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
    val enabled: Boolean = true,
    val showDot: Boolean = false,
    val isLiveConnected: Boolean = false,
)

@Composable
fun HarmonyBottomNavBar(
    destinations: List<HarmonyNavDestination>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.frostedBar)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEach { dest ->
                val selected = dest.id == selectedId
                val activeColor = when {
                    !dest.enabled -> colors.fontFourth
                    selected -> colors.brand
                    dest.isLiveConnected -> colors.confirm
                    else -> colors.fontSecondary
                }
                val contentColor by animateColorAsState(
                    targetValue = activeColor,
                    animationSpec = tween(180),
                    label = "navItemColor",
                )
                val pillBgColor by animateColorAsState(
                    targetValue = if (selected) colors.brandContainer else Color.Transparent,
                    animationSpec = tween(200),
                    label = "navPillBg",
                )
                val pillScale by animateFloatAsState(
                    targetValue = if (selected) 1f else 0.72f,
                    animationSpec = HarmonyMotion.standardSpring(),
                    label = "navPillScale",
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.06f else 1f,
                    animationSpec = HarmonyMotion.standardSpring(),
                    label = "navIconScale",
                )
                val interactionSource = remember { MutableInteractionSource() }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .harmonyPressScale(interactionSource, pressedScale = 0.93f, enabled = dest.enabled)
                        .clip(HarmonyTheme.shapes.lg)
                        .clickable(
                            enabled = dest.enabled,
                            interactionSource = interactionSource,
                            indication = ripple(bounded = true),
                        ) { onSelect(dest.id) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(52.dp)
                            .height(28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                                .graphicsLayer {
                                    scaleX = pillScale
                                }
                                .clip(HarmonyTheme.shapes.capsule)
                                .background(pillBgColor),
                        )
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.icon,
                            contentDescription = dest.label,
                            tint = contentColor,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                        if (dest.showDot || dest.isLiveConnected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 3.dp, end = 10.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (dest.showDot) colors.alert else colors.confirm),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = dest.label,
                        style = typography.captionMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun HarmonySideRail(
    destinations: List<HarmonyNavDestination>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography

    Row(modifier = modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .width(84.dp)
                .fillMaxHeight()
                .background(colors.frostedBar)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            destinations.forEach { dest ->
                val selected = dest.id == selectedId
                val activeColor = when {
                    !dest.enabled -> colors.fontFourth
                    selected -> colors.brand
                    dest.isLiveConnected -> colors.confirm
                    else -> colors.fontSecondary
                }
                val contentColor by animateColorAsState(
                    targetValue = activeColor,
                    animationSpec = tween(180),
                    label = "railItemColor",
                )
                val pillBgColor by animateColorAsState(
                    targetValue = if (selected) colors.brandContainer else Color.Transparent,
                    animationSpec = tween(200),
                    label = "railPillBg",
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.06f else 1f,
                    animationSpec = HarmonyMotion.standardSpring(),
                    label = "railIconScale",
                )
                val interactionSource = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .harmonyPressScale(interactionSource, pressedScale = 0.93f, enabled = dest.enabled)
                        .clip(HarmonyTheme.shapes.lg)
                        .background(pillBgColor)
                        .clickable(
                            enabled = dest.enabled,
                            interactionSource = interactionSource,
                            indication = ripple(bounded = true),
                        ) { onSelect(dest.id) }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.icon,
                            contentDescription = dest.label,
                            tint = contentColor,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                        if (dest.showDot || dest.isLiveConnected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (dest.showDot) colors.alert else colors.confirm),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = dest.label,
                        style = typography.captionMedium,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        VerticalDivider(thickness = 0.5.dp, color = colors.divider)
    }
}

/**
 * Compact floating HarmonyOS voice capsule shown when browsing other tabs while connected.
 */
@Composable
fun HarmonyMiniVoiceBar(
    serverName: String,
    channelName: String,
    isTalking: Boolean,
    isMuted: Boolean,
    isDeafened: Boolean,
    onOpenChannel: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleDeafen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography
    val interactionSource = remember { MutableInteractionSource() }
    val borderColor by animateColorAsState(
        targetValue = if (isTalking) colors.confirm else colors.divider,
        animationSpec = tween(160),
        label = "miniVoiceBorder",
    )
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .harmonyPressScale(interactionSource, pressedScale = 0.98f)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = HarmonyTheme.shapes.xl,
        color = colors.compBackgroundElevated,
        tonalElevation = 0.dp,
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.8.dp, borderColor, HarmonyTheme.shapes.xl)
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true),
                    onClick = onOpenChannel,
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (isTalking) colors.confirm else colors.brand),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channelName,
                    style = typography.subtitleSmall,
                    color = colors.fontPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = serverName,
                    style = typography.captionLarge,
                    color = colors.fontSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            HarmonyIconButton(
                icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                contentDescription = null,
                onClick = onToggleMute,
                containerColor = when {
                    isMuted -> colors.alertContainer
                    isTalking -> colors.confirm
                    else -> colors.compBackgroundSecondary
                },
                tint = when {
                    isMuted -> colors.alert
                    isTalking -> colors.onBrand
                    else -> colors.fontPrimary
                },
            )
            Spacer(modifier = Modifier.width(8.dp))
            HarmonyIconButton(
                icon = if (isDeafened) Icons.Rounded.HeadsetOff else Icons.Rounded.Headset,
                contentDescription = null,
                onClick = onToggleDeafen,
                containerColor = if (isDeafened) colors.alertContainer else colors.compBackgroundSecondary,
                tint = if (isDeafened) colors.alert else colors.fontPrimary,
            )
        }
    }
}
