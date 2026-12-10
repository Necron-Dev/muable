/*
 * Copyright (C) 2014 Andrew Comminos
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.viewmodel

import se.lublin.humla.model.IChannel
import se.lublin.humla.model.IUser
import se.lublin.humla.model.TalkState

data class ChannelModelInput(
    val id: Int,
    val name: String,
    val parentId: Int?,
    val position: Int,
    val isTemporary: Boolean,
    val hasDescription: Boolean,
    val description: String?,
    val subchannelUserCount: Int,
    val isLinkedToSelf: Boolean,
    val isCurrentChannel: Boolean,
    val isPinned: Boolean,
    val permissions: Int,
    val users: List<UserInfo>,
    val subchannels: List<ChannelModelInput>,
)

data class ChannelInfo(
    val id: Int,
    val name: String,
    val parentId: Int?,
    val position: Int,
    val isTemporary: Boolean,
    val hasDescription: Boolean,
    val description: String?,
    val subchannelUserCount: Int,
    val isLinkedToSelf: Boolean,
    val isCurrentChannel: Boolean,
    val isPinned: Boolean,
    val permissions: Int,
    val hasChildren: Boolean,
)

data class UserInfo(
    val session: Int,
    val userId: Int,
    val name: String,
    val channelId: Int,
    val channelPermissions: Int,
    val talkState: TalkState,
    val isSelfMuted: Boolean,
    val isSelfDeafened: Boolean,
    val isMuted: Boolean,
    val isDeafened: Boolean,
    val isSuppressed: Boolean,
    val isPrioritySpeaker: Boolean,
    val isRecording: Boolean,
    val isLocalMuted: Boolean,
    val isLocalIgnored: Boolean,
    val hasComment: Boolean,
    val comment: String?,
    val hash: String?,
    val texture: ByteArray?,
    val isSelf: Boolean,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is UserInfo) return false
        return session == other.session &&
            userId == other.userId &&
            name == other.name &&
            channelId == other.channelId &&
            channelPermissions == other.channelPermissions &&
            talkState == other.talkState &&
            isSelfMuted == other.isSelfMuted &&
            isSelfDeafened == other.isSelfDeafened &&
            isMuted == other.isMuted &&
            isDeafened == other.isDeafened &&
            isSuppressed == other.isSuppressed &&
            isPrioritySpeaker == other.isPrioritySpeaker &&
            isRecording == other.isRecording &&
            isLocalMuted == other.isLocalMuted &&
            isLocalIgnored == other.isLocalIgnored &&
            hasComment == other.hasComment &&
            comment == other.comment &&
            hash == other.hash &&
            isSelf == other.isSelf &&
            texture.contentEquals(other.texture)
    }

    override fun hashCode(): Int {
        var result = session
        result = 31 * result + name.hashCode()
        result = 31 * result + talkState.hashCode()
        result = 31 * result + isSelfMuted.hashCode()
        result = 31 * result + isSelfDeafened.hashCode()
        result = 31 * result + (texture?.contentHashCode() ?: 0)
        return result
    }
}

sealed interface ChannelTreeNode {
    val key: Long
    val depth: Int

    data class ChannelNode(
        val channel: ChannelInfo,
        override val depth: Int,
        val isExpanded: Boolean,
    ) : ChannelTreeNode {
        override val key: Long = (0x1L shl 32) or (channel.id.toLong() and 0xFFFFFFFFL)
    }

    data class UserNode(
        val user: UserInfo,
        override val depth: Int,
    ) : ChannelTreeNode {
        override val key: Long = (0x1L shl 33) or (user.session.toLong() and 0xFFFFFFFFL)
    }
}

object ChannelTreeBuilder {

    fun snapshotFromHumla(
        rootChannel: IChannel,
        selfSessionId: Int,
        selfChannel: IChannel?,
        pinnedIds: Set<Int>,
        selfLocalDeafened: Boolean = false,
    ): ChannelModelInput {
        val selfChannelId = selfChannel?.id ?: -1
        val linkedIds = selfChannel?.links?.mapNotNull { it?.id }?.toSet().orEmpty()

        fun convert(channel: IChannel): ChannelModelInput {
            val users = channel.users.filterNotNull().map { u ->
                UserInfo(
                    session = u.session,
                    userId = u.userId,
                    name = u.name ?: "",
                    channelId = channel.id,
                    channelPermissions = channel.permissions,
                    talkState = u.talkState ?: TalkState.PASSIVE,
                    isSelfMuted = u.isSelfMuted,
                    isSelfDeafened = if (u.session == selfSessionId) selfLocalDeafened else u.isSelfDeafened,
                    isMuted = u.isMuted,
                    isDeafened = u.isDeafened,
                    isSuppressed = u.isSuppressed,
                    isPrioritySpeaker = u.isPrioritySpeaker,
                    isRecording = u.isRecording,
                    isLocalMuted = u.isLocalMuted,
                    isLocalIgnored = u.isLocalIgnored,
                    hasComment = !u.comment.isNullOrEmpty() || u.commentHash != null,
                    comment = u.comment,
                    hash = u.hash,
                    texture = u.texture,
                    isSelf = u.session == selfSessionId,
                )
            }
            val subchannels = channel.subchannels.filterNotNull().map { convert(it) }
            return ChannelModelInput(
                id = channel.id,
                name = channel.name ?: "",
                parentId = channel.parent?.id,
                position = channel.position,
                isTemporary = channel.isTemporary,
                hasDescription = channel.description != null || channel.descriptionHash != null,
                description = channel.description,
                subchannelUserCount = channel.subchannelUserCount,
                isLinkedToSelf = linkedIds.contains(channel.id),
                isCurrentChannel = channel.id == selfChannelId,
                isPinned = pinnedIds.contains(channel.id),
                permissions = channel.permissions,
                users = users,
                subchannels = subchannels,
            )
        }

        return convert(rootChannel)
    }

    fun buildFlatList(
        root: ChannelModelInput,
        expandedOverrides: Map<Int, Boolean>,
        pinnedOnly: Boolean,
        pinnedIds: Set<Int>,
        searchQuery: String = "",
    ): List<ChannelTreeNode> {
        val roots: List<ChannelModelInput> = if (pinnedOnly) {
            findChannelsByIds(root, pinnedIds)
        } else {
            listOf(root)
        }

        val query = searchQuery.trim()
        val nodes = mutableListOf<ChannelTreeNode>()

        if (query.isNotEmpty()) {
            for (r in roots) {
                appendFiltered(r, depth = 0, query = query, out = nodes)
            }
            return nodes
        }

        for (r in roots) {
            appendNormal(r, depth = 0, expandedOverrides = expandedOverrides, out = nodes)
        }
        return nodes
    }

    fun flattenAllChannels(root: ChannelModelInput): List<ChannelInfo> {
        val result = mutableListOf<ChannelInfo>()
        fun walk(c: ChannelModelInput) {
            result += c.toInfo()
            c.subchannels.forEach(::walk)
        }
        walk(root)
        return result
    }

    private fun findChannelsByIds(root: ChannelModelInput, ids: Set<Int>): List<ChannelModelInput> {
        val found = mutableListOf<ChannelModelInput>()
        fun walk(c: ChannelModelInput) {
            if (ids.contains(c.id)) {
                found += c
            } else {
                c.subchannels.forEach(::walk)
            }
        }
        walk(root)
        return found
    }

    private fun appendNormal(
        channel: ChannelModelInput,
        depth: Int,
        expandedOverrides: Map<Int, Boolean>,
        out: MutableList<ChannelTreeNode>,
    ) {
        val hasChildren = channel.users.isNotEmpty() || channel.subchannels.isNotEmpty()
        val explicit = expandedOverrides[channel.id]
        val isExpanded = when {
            !hasChildren -> false
            explicit != null -> explicit
            else -> channel.subchannelUserCount > 0 || channel.isCurrentChannel
        }

        out += ChannelTreeNode.ChannelNode(
            channel = channel.toInfo(),
            depth = depth,
            isExpanded = isExpanded,
        )

        if (!isExpanded) return

        for (user in channel.users) {
            out += ChannelTreeNode.UserNode(user = user, depth = depth)
        }
        for (sub in channel.subchannels) {
            appendNormal(sub, depth + 1, expandedOverrides, out)
        }
    }

    private fun appendFiltered(
        channel: ChannelModelInput,
        depth: Int,
        query: String,
        out: MutableList<ChannelTreeNode>,
    ): Boolean {
        val channelMatches = channel.name.contains(query, ignoreCase = true)
        val matchingUsers = channel.users.filter { it.name.contains(query, ignoreCase = true) }
        val childNodes = mutableListOf<ChannelTreeNode>()
        var anySubMatches = false
        for (sub in channel.subchannels) {
            if (appendFiltered(sub, depth + 1, query, childNodes)) {
                anySubMatches = true
            }
        }

        val matches = channelMatches || matchingUsers.isNotEmpty() || anySubMatches
        if (!matches) return false

        out += ChannelTreeNode.ChannelNode(
            channel = channel.toInfo(),
            depth = depth,
            isExpanded = matchingUsers.isNotEmpty() || anySubMatches,
        )
        matchingUsers.forEach { user ->
            out += ChannelTreeNode.UserNode(user = user, depth = depth)
        }
        out += childNodes
        return true
    }

    private fun ChannelModelInput.toInfo(): ChannelInfo = ChannelInfo(
        id = id,
        name = name,
        parentId = parentId,
        position = position,
        isTemporary = isTemporary,
        hasDescription = hasDescription,
        description = description,
        subchannelUserCount = subchannelUserCount,
        isLinkedToSelf = isLinkedToSelf,
        isCurrentChannel = isCurrentChannel,
        isPinned = isPinned,
        permissions = permissions,
        hasChildren = users.isNotEmpty() || subchannels.isNotEmpty() || subchannelUserCount > 0,
    )
}
