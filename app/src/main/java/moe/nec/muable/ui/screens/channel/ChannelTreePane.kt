/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.channel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Comment
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.nec.muable.R
import moe.nec.muable.ui.components.HarmonyCard
import moe.nec.muable.ui.components.HarmonySearchBar
import moe.nec.muable.ui.components.UserAvatar
import moe.nec.muable.ui.theme.HarmonyMotion
import moe.nec.muable.ui.theme.HarmonyTheme
import moe.nec.muable.ui.viewmodel.ChannelInfo
import moe.nec.muable.ui.viewmodel.ChannelTreeNode
import moe.nec.muable.ui.viewmodel.ChatTarget
import moe.nec.muable.ui.viewmodel.UserInfo

@Composable
fun ChannelTreePane(
    nodes: List<ChannelTreeNode>,
    selfChannelId: Int,
    showUserCount: Boolean,
    showSearchBar: Boolean,
    searchQuery: String,
    pinnedMode: Boolean,
    chatTarget: ChatTarget?,
    onSearchQueryChange: (String) -> Unit,
    onToggleExpand: (Int, Boolean) -> Unit,
    onJoinChannel: (Int) -> Unit,
    onSelectChannelTarget: (ChannelInfo) -> Unit,
    onSelectUserTarget: (UserInfo) -> Unit,
    onOpenChannelMenu: (ChannelInfo) -> Unit,
    onOpenUserMenu: (UserInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography
    val listState = rememberLazyListState()

    LaunchedEffect(selfChannelId) {
        val index = nodes.indexOfFirst {
            it is ChannelTreeNode.ChannelNode && it.channel.id == selfChannelId
        }
        if (index >= 0) {
            listState.animateScrollToItem(index)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = showSearchBar,
            enter = expandVertically(tween(220, easing = HarmonyMotion.FrictionEasing)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
        ) {
            HarmonySearchBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = stringResource(R.string.searchHint),
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        HarmonyCard(modifier = Modifier.weight(1f)) {
            if (nodes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (pinnedMode) {
                            stringResource(R.string.empty_pinned_channels)
                        } else {
                            stringResource(R.string.empty_channel_tree)
                        },
                        style = typography.bodyMedium,
                        color = colors.fontSecondary,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 8.dp, horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(nodes, key = { it.key }) { node ->
                        when (node) {
                            is ChannelTreeNode.ChannelNode -> ChannelRowItem(
                                channel = node.channel,
                                depth = node.depth,
                                isExpanded = node.isExpanded,
                                showUserCount = showUserCount,
                                isChatTargeted = chatTarget?.channelId == node.channel.id,
                                onToggleExpand = { onToggleExpand(node.channel.id, node.isExpanded) },
                                onClick = { onSelectChannelTarget(node.channel) },
                                onJoin = { onJoinChannel(node.channel.id) },
                                onMore = { onOpenChannelMenu(node.channel) },
                                modifier = Modifier.animateItem(),
                            )
                            is ChannelTreeNode.UserNode -> UserRowItem(
                                user = node.user,
                                depth = node.depth,
                                isChatTargeted = chatTarget?.userSession == node.user.session,
                                onClick = { onSelectUserTarget(node.user) },
                                onMore = { onOpenUserMenu(node.user) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelRowItem(
    channel: ChannelInfo,
    depth: Int,
    isExpanded: Boolean,
    showUserCount: Boolean,
    isChatTargeted: Boolean,
    onToggleExpand: () -> Unit,
    onClick: () -> Unit,
    onJoin: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography
    val indentDp = (depth.coerceAtMost(6) * 16).dp
    val isSelected = channel.isCurrentChannel || isChatTargeted
    val targetRowBg = when {
        isChatTargeted -> colors.brand
        channel.isCurrentChannel -> colors.brand.copy(alpha = 0.88f)
        else -> Color.Transparent
    }
    val rowBg by animateColorAsState(
        targetValue = targetRowBg,
        animationSpec = tween(160),
        label = "channelRowBg",
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = HarmonyMotion.standardSpring(),
        label = "channelChevronRotation",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = indentDp)
            .clip(HarmonyTheme.shapes.md)
            .background(rowBg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onMore,
            )
            .padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (channel.hasChildren) {
            IconButton(
                onClick = onToggleExpand,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = if (isSelected) colors.onBrand.copy(alpha = 0.90f) else colors.fontSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = chevronRotation },
                )
            }
        } else {
            Spacer(modifier = Modifier.width(28.dp))
        }

        Icon(
            imageVector = Icons.Rounded.Folder,
            contentDescription = null,
            tint = if (isSelected) colors.onBrand else colors.fontSecondary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = channel.name,
            style = typography.bodyMedium.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                fontStyle = if (channel.isLinkedToSelf) {
                    FontStyle.Italic
                } else {
                    FontStyle.Normal
                },
            ),
            color = if (isSelected) colors.onBrand else colors.fontPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (channel.isPinned) {
            SmallStatusBadge(Icons.Rounded.PushPin, if (isSelected) colors.onBrand else colors.brand)
        }
        if (channel.isLinkedToSelf) {
            SmallStatusBadge(Icons.Rounded.Link, if (isSelected) colors.onBrand.copy(alpha = 0.92f) else colors.accentIndigo)
        }
        if (channel.hasDescription) {
            SmallStatusBadge(Icons.Rounded.Comment, if (isSelected) colors.onBrand.copy(alpha = 0.85f) else colors.fontTertiary)
        }

        if (showUserCount && channel.subchannelUserCount > 0) {
            Box(
                modifier = Modifier
                    .padding(start = 4.dp)
                    .clip(HarmonyTheme.shapes.capsule)
                    .background(if (isSelected) colors.onBrand.copy(alpha = 0.22f) else colors.compBackgroundSecondary)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = channel.subchannelUserCount.toString(),
                    style = typography.numericBadge,
                    color = if (isSelected) colors.onBrand else colors.fontSecondary,
                )
            }
        }

        if (!channel.isCurrentChannel) {
            IconButton(
                onClick = onJoin,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Login,
                    contentDescription = stringResource(R.string.channel_join),
                    tint = if (isSelected) colors.onBrand else colors.brand,
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        IconButton(
            onClick = onMore,
            modifier = Modifier.size(30.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = null,
                tint = if (isSelected) colors.onBrand.copy(alpha = 0.88f) else colors.fontTertiary,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UserRowItem(
    user: UserInfo,
    depth: Int,
    isChatTargeted: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography
    val indentDp = ((depth + 1).coerceAtMost(6) * 16).dp
    val rowBg by animateColorAsState(
        targetValue = if (isChatTargeted) colors.brand.copy(alpha = 0.88f) else Color.Transparent,
        animationSpec = tween(160),
        label = "userRowBg",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = indentDp)
            .clip(HarmonyTheme.shapes.md)
            .background(rowBg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onMore,
            )
            .padding(start = 8.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(
            name = user.name,
            texture = user.texture,
            talkState = user.talkState,
            isSelfMuted = user.isSelfMuted,
            isSelfDeafened = user.isSelfDeafened,
            isServerMuted = user.isMuted,
            isServerDeafened = user.isDeafened,
            isSuppressed = user.isSuppressed,
            size = 28.dp,
        )
        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = user.name,
            style = typography.bodyMedium.copy(
                fontWeight = if (user.isSelf || isChatTargeted) FontWeight.Bold else FontWeight.Normal,
            ),
            color = when {
                isChatTargeted -> colors.onBrand
                user.isSelf -> colors.brand
                else -> colors.fontPrimary
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (user.isPrioritySpeaker) {
            SmallStatusBadge(Icons.Rounded.Star, if (isChatTargeted) colors.onBrand else colors.warning)
        }
        if (user.isLocalMuted) {
            SmallStatusBadge(Icons.Rounded.VolumeOff, if (isChatTargeted) colors.onBrand.copy(alpha = 0.90f) else colors.alert)
        }
        if (user.isSelfMuted || user.isMuted || user.isSuppressed) {
            SmallStatusBadge(
                Icons.Rounded.MicOff,
                when {
                    isChatTargeted -> colors.onBrand.copy(alpha = 0.90f)
                    user.isSelfMuted -> colors.alert
                    else -> colors.accentIndigo
                },
            )
        }
        if (user.isSelfDeafened || user.isDeafened) {
            SmallStatusBadge(
                Icons.Rounded.HeadsetOff,
                when {
                    isChatTargeted -> colors.onBrand.copy(alpha = 0.90f)
                    user.isSelfDeafened -> colors.alert
                    else -> colors.accentIndigo
                },
            )
        }
        if (user.hasComment) {
            SmallStatusBadge(Icons.Rounded.Comment, if (isChatTargeted) colors.onBrand.copy(alpha = 0.85f) else colors.fontTertiary)
        }

        IconButton(
            onClick = onMore,
            modifier = Modifier.size(30.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = null,
                tint = if (isChatTargeted) colors.onBrand.copy(alpha = 0.88f) else colors.fontTertiary,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun SmallStatusBadge(icon: ImageVector, tint: Color) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .size(14.dp),
    )
}
