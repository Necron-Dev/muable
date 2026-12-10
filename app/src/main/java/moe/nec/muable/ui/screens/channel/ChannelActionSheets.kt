/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.channel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Comment
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import se.lublin.humla.net.Permissions
import moe.nec.muable.R
import moe.nec.muable.ui.components.HarmonyBottomSheet
import moe.nec.muable.ui.components.HarmonyDestructiveButton
import moe.nec.muable.ui.components.HarmonyDialog
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyListRow
import moe.nec.muable.ui.components.HarmonyPrimaryButton
import moe.nec.muable.ui.components.HarmonySecondaryButton
import moe.nec.muable.ui.components.HarmonySegmentItem
import moe.nec.muable.ui.components.HarmonySegmentedControl
import moe.nec.muable.ui.components.HarmonySwitch
import moe.nec.muable.ui.components.HarmonyTextField
import moe.nec.muable.ui.theme.HarmonyTheme
import moe.nec.muable.ui.viewmodel.ChannelInfo
import moe.nec.muable.ui.viewmodel.UserInfo
import moe.nec.muable.util.HtmlUtils

@Composable
fun ChannelActionSheet(
    channel: ChannelInfo,
    selfPermissions: Int,
    onDismiss: () -> Unit,
    onJoin: () -> Unit,
    onAddSubchannel: () -> Unit,
    onEditChannel: () -> Unit,
    onRemoveChannel: () -> Unit,
    onToggleLink: () -> Unit,
    onUnlinkAll: () -> Unit,
    onConfigureShout: () -> Unit,
    onViewDescription: () -> Unit,
    onTogglePin: () -> Unit,
) {
    val perms = if (channel.id == 0) selfPermissions else channel.permissions
    val canWrite = (perms and Permissions.Write) > 0

    HarmonyBottomSheet(
        title = channel.name,
        subtitle = "${channel.subchannelUserCount} users",
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            if (!channel.isCurrentChannel) {
                HarmonyListRow(
                    title = stringResource(R.string.channel_join),
                    leadingIcon = Icons.AutoMirrored.Rounded.Login,
                    onClick = { onDismiss(); onJoin() },
                )
                HarmonyDivider(startIndent = 64.dp)
            }
            HarmonyListRow(
                title = stringResource(R.string.channel_add),
                leadingIcon = Icons.Rounded.Add,
                onClick = { onDismiss(); onAddSubchannel() },
            )
            if (canWrite) {
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.edit),
                    leadingIcon = Icons.Rounded.Edit,
                    onClick = { onDismiss(); onEditChannel() },
                )
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.remove),
                    leadingIcon = Icons.Rounded.Delete,
                    destructive = true,
                    onClick = { onDismiss(); onRemoveChannel() },
                )
            }
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.context_channel_link),
                leadingIcon = Icons.Rounded.Link,
                trailingContent = {
                    if (channel.isLinkedToSelf) {
                        androidx.compose.material3.Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = HarmonyTheme.colors.brand,
                        )
                    }
                },
                onClick = { onDismiss(); onToggleLink() },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.context_channel_unlink_all),
                leadingIcon = Icons.Rounded.LinkOff,
                onClick = { onDismiss(); onUnlinkAll() },
            )
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.context_channel_shout),
                leadingIcon = Icons.Rounded.Campaign,
                onClick = { onDismiss(); onConfigureShout() },
            )
            if (channel.hasDescription) {
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.channel_menu_view_description),
                    leadingIcon = Icons.Rounded.Comment,
                    onClick = { onDismiss(); onViewDescription() },
                )
            }
            HarmonyDivider(startIndent = 64.dp)
            HarmonyListRow(
                title = stringResource(R.string.channel_menu_pin),
                leadingIcon = Icons.Rounded.PushPin,
                trailingContent = {
                    HarmonySwitch(
                        checked = channel.isPinned,
                        onCheckedChange = { onDismiss(); onTogglePin() },
                    )
                },
                onClick = { onDismiss(); onTogglePin() },
            )
        }
    }
}

@Composable
fun UserActionSheet(
    user: UserInfo,
    selfPermissions: Int,
    onDismiss: () -> Unit,
    onSendDirectMessage: () -> Unit,
    onKick: () -> Unit,
    onBan: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleDeafen: () -> Unit,
    onMove: () -> Unit,
    onTogglePriority: () -> Unit,
    onToggleLocalMute: () -> Unit,
    onToggleIgnoreMessages: () -> Unit,
    onViewComment: () -> Unit,
    onChangeComment: () -> Unit,
    onResetComment: () -> Unit,
    onRegisterUser: () -> Unit,
) {
    val perms = selfPermissions
    val channelPerms = if (user.channelId != 0) user.channelPermissions else perms
    val self = user.isSelf

    val showKick = !self && (perms and (Permissions.Kick or Permissions.Ban or Permissions.Write)) > 0
    val showBan = !self && (perms and (Permissions.Ban or Permissions.Write)) > 0
    val showMute = (channelPerms and (Permissions.Write or Permissions.MuteDeafen)) > 0 &&
        (!self || user.isMuted || user.isSuppressed)
    val showDeafen = (channelPerms and (Permissions.Write or Permissions.MuteDeafen)) > 0 &&
        (!self || user.isDeafened)
    val showPriority = (channelPerms and (Permissions.Write or Permissions.MuteDeafen)) > 0
    val showMove = !self && (perms and Permissions.Move) > 0
    val showResetComment = !self && user.hasComment && (perms and (Permissions.Move or Permissions.Write)) > 0
    val showRegister = user.userId < 0 && !user.hash.isNullOrEmpty() &&
        (perms and ((if (self) Permissions.SelfRegister else Permissions.Register) or Permissions.Write)) > 0

    HarmonyBottomSheet(
        title = user.name,
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            HarmonyListRow(
                title = stringResource(R.string.send_message),
                leadingIcon = Icons.Rounded.Chat,
                onClick = { onDismiss(); onSendDirectMessage() },
            )
            if (!self) {
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.user_menu_local_mute),
                    leadingIcon = Icons.Rounded.VolumeOff,
                    trailingContent = {
                        HarmonySwitch(checked = user.isLocalMuted, onCheckedChange = { onToggleLocalMute() })
                    },
                    onClick = { onToggleLocalMute(); onDismiss() },
                )
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.user_menu_ignore_messages),
                    leadingIcon = Icons.Rounded.Block,
                    trailingContent = {
                        HarmonySwitch(checked = user.isLocalIgnored, onCheckedChange = { onToggleIgnoreMessages() })
                    },
                    onClick = { onToggleIgnoreMessages(); onDismiss() },
                )
            }
            if (user.hasComment) {
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.user_menu_view_comment),
                    leadingIcon = Icons.Rounded.Comment,
                    onClick = { onDismiss(); onViewComment() },
                )
            }
            if (self) {
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.user_menu_change_comment),
                    leadingIcon = Icons.Rounded.Edit,
                    onClick = { onDismiss(); onChangeComment() },
                )
            }
            if (showResetComment) {
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.user_menu_reset_comment),
                    leadingIcon = Icons.Rounded.Delete,
                    onClick = { onDismiss(); onResetComment() },
                )
            }
            if (showMove) {
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.user_menu_move),
                    leadingIcon = Icons.Rounded.DriveFileMove,
                    onClick = { onDismiss(); onMove() },
                )
            }
            if (showMute) {
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.user_menu_mute),
                    leadingIcon = Icons.Rounded.MicOff,
                    trailingContent = {
                        HarmonySwitch(
                            checked = user.isMuted || user.isSuppressed,
                            onCheckedChange = { onToggleMute(); onDismiss() },
                        )
                    },
                    onClick = { onToggleMute(); onDismiss() },
                )
            }
            if (showDeafen) {
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.user_menu_deafen),
                    leadingIcon = Icons.Rounded.HeadsetOff,
                    trailingContent = {
                        HarmonySwitch(
                            checked = user.isDeafened,
                            onCheckedChange = { onToggleDeafen(); onDismiss() },
                        )
                    },
                    onClick = { onToggleDeafen(); onDismiss() },
                )
            }
            if (showPriority) {
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.user_menu_priority_speaker),
                    leadingIcon = Icons.Rounded.Star,
                    trailingContent = {
                        HarmonySwitch(
                            checked = user.isPrioritySpeaker,
                            onCheckedChange = { onTogglePriority(); onDismiss() },
                        )
                    },
                    onClick = { onTogglePriority(); onDismiss() },
                )
            }
            if (showRegister) {
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.user_menu_register),
                    leadingIcon = Icons.Rounded.HowToReg,
                    onClick = { onDismiss(); onRegisterUser() },
                )
            }
            if (showKick) {
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.user_menu_kick),
                    leadingIcon = Icons.Rounded.PersonRemove,
                    destructive = true,
                    onClick = { onDismiss(); onKick() },
                )
            }
            if (showBan) {
                HarmonyDivider(startIndent = 64.dp)
                HarmonyListRow(
                    title = stringResource(R.string.user_menu_ban),
                    leadingIcon = Icons.Rounded.Block,
                    destructive = true,
                    onClick = { onDismiss(); onBan() },
                )
            }
        }
    }
}

@Composable
fun ChannelEditSheet(
    parentChannel: ChannelInfo,
    selfPermissions: Int,
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String, position: Int, temporary: Boolean) -> Unit,
) {
    val combinedPerms = selfPermissions or parentChannel.permissions
    val canMakePerm = (combinedPerms and Permissions.MakeChannel) > 0
    val canMakeTemp = (combinedPerms and Permissions.MakeTempChannel) > 0
    val onlyTemp = canMakeTemp && !canMakePerm

    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var positionText by remember { mutableStateOf("0") }
    var temporary by remember { mutableStateOf(onlyTemp) }

    HarmonyBottomSheet(
        title = stringResource(R.string.channel_add),
        subtitle = parentChannel.name,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HarmonyTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.name),
            )
            HarmonyTextField(
                value = description,
                onValueChange = { description = it },
                label = stringResource(R.string.description),
                singleLine = false,
                minLines = 2,
            )
            HarmonyTextField(
                value = positionText,
                onValueChange = { positionText = it },
                label = stringResource(R.string.position),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.temporary),
                    style = HarmonyTheme.typography.bodyLarge,
                    color = HarmonyTheme.colors.fontPrimary,
                    modifier = Modifier.weight(1f),
                )
                HarmonySwitch(
                    checked = temporary,
                    enabled = !onlyTemp,
                    onCheckedChange = { temporary = it },
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HarmonySecondaryButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                HarmonyPrimaryButton(
                    text = stringResource(R.string.add),
                    enabled = name.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onCreate(
                            name.trim(),
                            description,
                            positionText.toIntOrNull() ?: 0,
                            temporary,
                        )
                    },
                )
            }
        }
    }
}

@Composable
fun ShoutConfigureSheet(
    channelName: String,
    onDismiss: () -> Unit,
    onConfirm: (includeSubchannels: Boolean, includeLinked: Boolean) -> Unit,
) {
    var includeSubchannels by remember { mutableStateOf(false) }
    var includeLinked by remember { mutableStateOf(false) }

    HarmonyBottomSheet(
        title = stringResource(R.string.shout_configure),
        subtitle = channelName,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.shout_include_subchannels),
                    style = HarmonyTheme.typography.bodyLarge,
                    color = HarmonyTheme.colors.fontPrimary,
                    modifier = Modifier.weight(1f),
                )
                HarmonySwitch(checked = includeSubchannels, onCheckedChange = { includeSubchannels = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.shout_include_linked),
                    style = HarmonyTheme.typography.bodyLarge,
                    color = HarmonyTheme.colors.fontPrimary,
                    modifier = Modifier.weight(1f),
                )
                HarmonySwitch(checked = includeLinked, onCheckedChange = { includeLinked = it })
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HarmonySecondaryButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                HarmonyPrimaryButton(
                    text = stringResource(R.string.confirm),
                    onClick = { onConfirm(includeSubchannels, includeLinked) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun CommentSheet(
    title: String,
    initialHtml: String?,
    isEditable: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val colors = HarmonyTheme.colors
    var mode by remember(isEditable) { mutableStateOf(if (isEditable) "edit" else "view") }
    var source by remember(initialHtml) { mutableStateOf(initialHtml.orEmpty()) }

    HarmonyBottomSheet(
        title = title,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HarmonySegmentedControl(
                items = listOf(
                    HarmonySegmentItem("view", stringResource(R.string.comment_view)),
                    HarmonySegmentItem(
                        "edit",
                        stringResource(if (isEditable) R.string.comment_edit_source else R.string.comment_view_source),
                    ),
                ),
                selectedId = mode,
                onSelect = { mode = it },
            )

            if (mode == "view") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 300.dp)
                        .clip(HarmonyTheme.shapes.lg)
                        .background(colors.compBackgroundSecondary)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                ) {
                    Text(
                        text = if (initialHtml == null && source.isEmpty()) {
                            "Loading..."
                        } else {
                            HtmlUtils.stripHtml(source).ifEmpty { source }
                        },
                        style = HarmonyTheme.typography.bodyMedium,
                        color = colors.fontPrimary,
                    )
                }
            } else {
                HarmonyTextField(
                    value = source,
                    onValueChange = { if (isEditable) source = it },
                    label = stringResource(if (isEditable) R.string.comment_edit_source else R.string.comment_view_source),
                    singleLine = false,
                    minLines = 5,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HarmonySecondaryButton(
                    text = stringResource(R.string.close),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                if (isEditable) {
                    HarmonyPrimaryButton(
                        text = stringResource(R.string.save),
                        onClick = { onSave(source) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun MoveUserSheet(
    userName: String,
    channels: List<ChannelInfo>,
    onDismiss: () -> Unit,
    onSelectChannel: (Int) -> Unit,
) {
    HarmonyBottomSheet(
        title = stringResource(R.string.user_menu_move),
        subtitle = userName,
        onDismiss = onDismiss,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
        ) {
            items(channels, key = { it.id }) { chan ->
                HarmonyListRow(
                    title = chan.name,
                    onClick = { onSelectChannel(chan.id) },
                )
                HarmonyDivider()
            }
        }
    }
}

@Composable
fun KickBanDialog(
    userName: String,
    isBan: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    HarmonyDialog(
        title = stringResource(if (isBan) R.string.user_menu_ban else R.string.user_menu_kick),
        onDismiss = onDismiss,
        buttons = {
            HarmonySecondaryButton(
                text = stringResource(android.R.string.cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            HarmonyDestructiveButton(
                text = stringResource(if (isBan) R.string.user_menu_ban else R.string.user_menu_kick),
                onClick = { onConfirm(reason) },
                modifier = Modifier.weight(1f),
            )
        },
    ) {
        Text(
            text = userName,
            style = HarmonyTheme.typography.bodyMedium,
            color = HarmonyTheme.colors.fontSecondary,
        )
        Spacer(modifier = Modifier.height(10.dp))
        HarmonyTextField(
            value = reason,
            onValueChange = { reason = it },
            label = stringResource(R.string.hint_reason),
        )
    }
}
