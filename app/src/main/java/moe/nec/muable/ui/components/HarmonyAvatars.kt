/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import se.lublin.humla.model.TalkState
import moe.nec.muable.ui.theme.HarmonyTheme

@Composable
fun UserAvatar(
    name: String,
    texture: ByteArray?,
    talkState: TalkState,
    isSelfMuted: Boolean,
    isSelfDeafened: Boolean,
    isServerMuted: Boolean,
    isServerDeafened: Boolean,
    isSuppressed: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography

    val isSpeaking = talkState == TalkState.TALKING ||
        talkState == TalkState.SHOUTING ||
        talkState == TalkState.WHISPERING

    val ringColor = when {
        talkState == TalkState.SHOUTING || talkState == TalkState.WHISPERING -> colors.warning
        talkState == TalkState.TALKING -> colors.confirm
        isSelfDeafened || isSelfMuted -> colors.alert
        isServerDeafened || isServerMuted || isSuppressed -> colors.accentIndigo
        else -> colors.divider
    }

    val bitmap = remember(texture) {
        texture?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    val initial = remember(name) {
        name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    }

    val infiniteTransition = rememberInfiniteTransition(label = "voicePulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseScale",
    )

    Box(
        modifier = modifier.size(size + 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isSpeaking) {
            Box(
                modifier = Modifier
                    .size(size)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(ringColor.copy(alpha = 0.24f)),
            )
        }

        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    if (isSpeaking) ringColor.copy(alpha = 0.18f) else colors.brandContainer,
                )
                .border(
                    width = if (isSpeaking || isSelfMuted || isSelfDeafened || isServerMuted || isServerDeafened) 2.dp else 1.dp,
                    color = ringColor,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(size)
                        .clip(CircleShape),
                )
            } else {
                Text(
                    text = initial,
                    style = typography.subtitleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isSpeaking) ringColor else colors.brand,
                )
            }
        }
    }
}

@Composable
fun PingBadge(
    latencyMs: Int?,
    modifier: Modifier = Modifier,
) {
    val colors = HarmonyTheme.colors
    val (bg, fg, label) = when {
        latencyMs == null || latencyMs < 0 -> Triple(colors.compBackgroundSecondary, colors.fontTertiary, "-- ms")
        latencyMs < 80 -> Triple(colors.confirmContainer, colors.confirm, "${latencyMs} ms")
        latencyMs < 180 -> Triple(colors.warningContainer, colors.warning, "${latencyMs} ms")
        else -> Triple(colors.alertContainer, colors.alert, "${latencyMs} ms")
    }
    Box(
        modifier = modifier
            .clip(HarmonyTheme.shapes.capsule)
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            style = HarmonyTheme.typography.numericBadge,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
fun StatusChip(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(HarmonyTheme.shapes.capsule)
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = HarmonyTheme.typography.captionLarge,
            color = contentColor,
            maxLines = 1,
        )
    }
}
