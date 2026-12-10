/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.servers

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import se.lublin.humla.model.Server
import moe.nec.muable.R
import moe.nec.muable.servers.ServerInfoResponse
import moe.nec.muable.ui.components.HarmonyBottomSheet
import moe.nec.muable.ui.components.HarmonyCard
import moe.nec.muable.ui.components.HarmonyDestructiveButton
import moe.nec.muable.ui.components.HarmonyDialog
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyIconButton
import moe.nec.muable.ui.components.HarmonyLargeTopBar
import moe.nec.muable.ui.components.HarmonyListRow
import moe.nec.muable.ui.components.HarmonyPrimaryButton
import moe.nec.muable.ui.components.HarmonySecondaryButton
import moe.nec.muable.ui.components.PingBadge
import moe.nec.muable.ui.components.StatusChip
import moe.nec.muable.ui.theme.HarmonyTheme
import moe.nec.muable.ui.viewmodel.ConnectionUiState
import moe.nec.muable.util.MumbleUriParser

@Composable
fun FavouriteServersScreen(
    servers: List<Server>,
    pings: Map<Long, ServerInfoResponse>,
    connection: ConnectionUiState,
    defaultUsername: String,
    isExpandedWidth: Boolean,
    onConnect: (Server) -> Unit,
    onSaveServer: (Server, Boolean) -> Unit,
    onDeleteServer: (Server) -> Unit,
    onRefreshPings: () -> Unit,
    onOpenTokensForServer: (Server) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography
    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 20 }
    }

    var editDialogMode by remember { mutableStateOf<Pair<ServerEditMode, Server?>?>(null) }
    var actionSheetServer by remember { mutableStateOf<Server?>(null) }
    var deleteConfirmServer by remember { mutableStateOf<Server?>(null) }

    val connectedServerId = (connection as? ConnectionUiState.Connected)?.server?.id
    val horizontalPad = if (isExpandedWidth) {
        HarmonyTheme.spacing.screenHorizontalExpanded
    } else {
        HarmonyTheme.spacing.screenHorizontalCompact
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary),
    ) {
        HarmonyLargeTopBar(
            title = stringResource(R.string.drawer_header_servers),
            isScrolled = isScrolled,
            horizontalPadding = horizontalPad,
            actions = {
                HarmonyIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = null,
                    onClick = onRefreshPings,
                )
                HarmonyIconButton(
                    icon = Icons.Rounded.Bolt,
                    contentDescription = stringResource(R.string.quickConnect),
                    onClick = { editDialogMode = ServerEditMode.QUICK_CONNECT to null },
                )
                HarmonyIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.add),
                    onClick = { editDialogMode = ServerEditMode.ADD to null },
                    containerColor = colors.brand,
                    tint = colors.onBrand,
                )
            },
        )

        AnimatedContent(
            targetState = servers.isEmpty(),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "serverListEmptyState",
            modifier = Modifier.fillMaxSize(),
        ) { isEmpty ->
            if (isEmpty) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(colors.brandContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Dns,
                                contentDescription = null,
                                tint = colors.brand,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.drawer_favorites),
                            style = typography.titleSmall,
                            color = colors.fontPrimary,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.no_servers),
                            style = typography.bodyMedium,
                            color = colors.fontSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        HarmonyPrimaryButton(
                            text = stringResource(R.string.add),
                            icon = Icons.Rounded.Add,
                            onClick = { editDialogMode = ServerEditMode.ADD to null },
                        )
                    }
                }
            } else if (isExpandedWidth) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 320.dp),
                    contentPadding = PaddingValues(
                        start = horizontalPad,
                        top = 12.dp,
                        end = horizontalPad,
                        bottom = 12.dp + HarmonyTheme.spacing.miniVoiceOverlayClearance,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(servers, key = { it.id }) { server ->
                        FavouriteServerCard(
                            server = server,
                            ping = pings[server.id],
                            isActive = connectedServerId == server.id,
                            onClick = { onConnect(server) },
                            onMoreClick = { actionSheetServer = server },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        start = horizontalPad,
                        top = 10.dp,
                        end = horizontalPad,
                        bottom = 16.dp + HarmonyTheme.spacing.miniVoiceOverlayClearance,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(servers, key = { it.id }) { server ->
                        FavouriteServerCard(
                            server = server,
                            ping = pings[server.id],
                            isActive = connectedServerId == server.id,
                            onClick = { onConnect(server) },
                            onMoreClick = { actionSheetServer = server },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }

    editDialogMode?.let { (mode, server) ->
        ServerEditSheet(
            mode = mode,
            initialServer = server,
            defaultUsername = defaultUsername,
            onDismiss = { editDialogMode = null },
            onSubmit = { edited ->
                editDialogMode = null
                when (mode) {
                    ServerEditMode.ADD -> onSaveServer(edited, false)
                    ServerEditMode.EDIT -> onSaveServer(edited, true)
                    ServerEditMode.QUICK_CONNECT -> onConnect(edited)
                }
            },
        )
    }

    actionSheetServer?.let { server ->
        HarmonyBottomSheet(
            title = server.name ?: server.host.orEmpty(),
            subtitle = formatAddress(server),
            onDismiss = { actionSheetServer = null },
        ) {
            HarmonyListRow(
                title = stringResource(R.string.connect),
                leadingIcon = Icons.Rounded.PlayArrow,
                onClick = {
                    actionSheetServer = null
                    onConnect(server)
                },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.edit),
                leadingIcon = Icons.Rounded.Edit,
                onClick = {
                    actionSheetServer = null
                    editDialogMode = ServerEditMode.EDIT to server
                },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.drawer_tokens),
                leadingIcon = Icons.Rounded.Key,
                onClick = {
                    actionSheetServer = null
                    onOpenTokensForServer(server)
                },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.share),
                leadingIcon = Icons.Rounded.Share,
                onClick = {
                    actionSheetServer = null
                    val url = MumbleUriParser.formatShareUrl(server)
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        putExtra(Intent.EXTRA_TEXT, resources.getString(R.string.shareMessage, url))
                        type = "text/plain"
                    }
                    context.startActivity(Intent.createChooser(sendIntent, null))
                },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.delete),
                leadingIcon = Icons.Rounded.Delete,
                destructive = true,
                onClick = {
                    actionSheetServer = null
                    deleteConfirmServer = server
                },
            )
        }
    }

    deleteConfirmServer?.let { server ->
        HarmonyDialog(
            title = stringResource(R.string.delete),
            onDismiss = { deleteConfirmServer = null },
            buttons = {
                HarmonySecondaryButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = { deleteConfirmServer = null },
                    modifier = Modifier.weight(1f),
                )
                HarmonyDestructiveButton(
                    text = stringResource(R.string.delete),
                    onClick = {
                        deleteConfirmServer = null
                        onDeleteServer(server)
                    },
                    modifier = Modifier.weight(1f),
                )
            },
        ) {
            Text(
                text = stringResource(R.string.confirm_delete_server),
                style = typography.bodyMedium,
                color = colors.fontSecondary,
            )
        }
    }
}

@Composable
private fun FavouriteServerCard(
    server: Server,
    ping: ServerInfoResponse?,
    isActive: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography
    val isOnline = ping != null && !ping.isDummy

    HarmonyCard(
        modifier = modifier,
        border = if (isActive) BorderStroke(1.5.dp, colors.brand) else null,
        onClick = onClick,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(HarmonyTheme.shapes.md)
                        .background(if (isActive) colors.brandContainer else colors.compBackgroundSecondary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = null,
                        tint = if (isActive) colors.brand else colors.fontSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = server.name ?: server.host.orEmpty(),
                            style = typography.subtitleMedium,
                            color = colors.fontPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isActive) {
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusChip(
                                text = stringResource(R.string.connected),
                                containerColor = colors.confirmContainer,
                                contentColor = colors.confirm,
                            )
                        }
                    }
                    Text(
                        text = formatAddress(server),
                        style = typography.bodySmall,
                        color = colors.fontSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                HarmonyIconButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = null,
                    onClick = onMoreClick,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(HarmonyTheme.shapes.capsule)
                        .background(colors.compBackgroundSecondary)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = colors.fontSecondary,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = server.username.orEmpty(),
                        style = typography.captionLarge,
                        color = colors.fontSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                when {
                    ping == null -> StatusChip(
                        text = "…",
                        containerColor = colors.compBackgroundSecondary,
                        contentColor = colors.fontTertiary,
                    )
                    isOnline -> {
                        Row(
                            modifier = Modifier
                                .clip(HarmonyTheme.shapes.capsule)
                                .background(colors.compBackgroundSecondary)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = null,
                                tint = colors.fontSecondary,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${ping.currentUsers}/${ping.maximumUsers}",
                                style = typography.numericBadge,
                                color = colors.fontSecondary,
                            )
                        }
                        PingBadge(latencyMs = ping.latency)
                    }
                    else -> StatusChip(
                        text = stringResource(R.string.offline),
                        containerColor = colors.alertContainer,
                        contentColor = colors.alert,
                    )
                }
            }
        }
    }
}

private fun formatAddress(server: Server): String {
    val host = server.host.orEmpty()
    return if (server.port == 0) host else "$host:${server.port}"
}
