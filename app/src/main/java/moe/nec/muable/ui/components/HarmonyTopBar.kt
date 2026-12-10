/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.nec.muable.ui.theme.HarmonyMotion
import moe.nec.muable.ui.theme.HarmonyTheme
import moe.nec.muable.ui.theme.harmonyPressScale

@Composable
fun HarmonyIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = HarmonyTheme.colors.compBackgroundSecondary,
    tint: Color = HarmonyTheme.colors.fontPrimary,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(40.dp)
            .harmonyPressScale(interactionSource, pressedScale = 0.90f, enabled = enabled)
            .clip(CircleShape)
            .background(if (enabled) containerColor else containerColor.copy(alpha = 0.4f))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else HarmonyTheme.colors.fontFourth,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * HarmonyOS Large Title Bar that transitions cleanly to a frosted compact header when scrolled.
 */
@Composable
fun HarmonyLargeTopBar(
    title: String,
    isScrolled: Boolean,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    horizontalPadding: androidx.compose.ui.unit.Dp = HarmonyTheme.spacing.screenHorizontalCompact,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography
    val bgColor by animateColorAsState(
        targetValue = if (isScrolled) colors.frostedBar else colors.backgroundPrimary,
        animationSpec = tween(180),
        label = "topBarBg",
    )
    val collapsedTitleAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(200, easing = HarmonyMotion.FrictionEasing),
        label = "collapsedTitleAlpha",
    )
    val collapsedSlidePx = with(LocalDensity.current) { 8.dp.toPx() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(bgColor)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        alpha = collapsedTitleAlpha
                        translationY = (1f - collapsedTitleAlpha) * collapsedSlidePx
                    },
            ) {
                Text(
                    text = title,
                    style = typography.titleSmall,
                    color = colors.fontPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = typography.captionMedium,
                        color = colors.fontSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }

        AnimatedVisibility(
            visible = !isScrolled,
            enter = expandVertically(tween(240, easing = HarmonyMotion.FrictionEasing)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(200, easing = HarmonyMotion.FrictionEasing)) + fadeOut(tween(140)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding)
                    .padding(top = 2.dp, bottom = 12.dp),
            ) {
                Text(
                    text = title,
                    style = typography.titleLarge,
                    color = colors.fontPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = typography.bodyMedium,
                        color = colors.fontSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier.alpha(collapsedTitleAlpha),
            thickness = 0.5.dp,
            color = colors.divider,
        )
    }
}

/**
 * HarmonyOS sub-page title bar with circular back navigation and compact title.
 */
@Composable
fun HarmonySubpageTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    isScrolled: Boolean = false,
    horizontalPadding: androidx.compose.ui.unit.Dp = HarmonyTheme.spacing.screenHorizontalCompact,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography
    val bgColor by animateColorAsState(
        targetValue = if (isScrolled) colors.frostedBar else colors.backgroundPrimary,
        animationSpec = tween(180),
        label = "subTopBarBg",
    )
    val dividerAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(180),
        label = "subTopBarDivider",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                HarmonyIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    onClick = onBack,
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = typography.titleSmall,
                    color = colors.fontPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = typography.captionLarge,
                        color = colors.fontSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        HorizontalDivider(
            modifier = Modifier.alpha(dividerAlpha),
            thickness = 0.5.dp,
            color = colors.divider,
        )
    }
}
