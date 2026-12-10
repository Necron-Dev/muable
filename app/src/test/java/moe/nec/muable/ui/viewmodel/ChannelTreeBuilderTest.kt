/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import se.lublin.humla.model.TalkState

class ChannelTreeBuilderTest {

    private fun user(session: Int, name: String, channelId: Int): UserInfo = UserInfo(
        session = session,
        userId = session,
        name = name,
        channelId = channelId,
        channelPermissions = 0,
        talkState = TalkState.PASSIVE,
        isSelfMuted = false,
        isSelfDeafened = false,
        isMuted = false,
        isDeafened = false,
        isSuppressed = false,
        isPrioritySpeaker = false,
        isRecording = false,
        isLocalMuted = false,
        isLocalIgnored = false,
        hasComment = false,
        comment = null,
        hash = null,
        texture = null,
        isSelf = session == 1,
    )

    private fun channel(
        id: Int,
        name: String,
        parentId: Int? = null,
        subchannelUserCount: Int = 0,
        isCurrent: Boolean = false,
        isPinned: Boolean = false,
        users: List<UserInfo> = emptyList(),
        subchannels: List<ChannelModelInput> = emptyList(),
    ): ChannelModelInput = ChannelModelInput(
        id = id,
        name = name,
        parentId = parentId,
        position = 0,
        isTemporary = false,
        hasDescription = false,
        description = null,
        subchannelUserCount = subchannelUserCount,
        isLinkedToSelf = false,
        isCurrentChannel = isCurrent,
        isPinned = isPinned,
        permissions = 0,
        users = users,
        subchannels = subchannels,
    )

    private fun sampleTree(): ChannelModelInput {
        val afkSub = channel(id = 3, name = "Deep AFK", parentId = 2)
        val emptyAfk = channel(
            id = 2,
            name = "AFK",
            parentId = 0,
            subchannelUserCount = 0,
            subchannels = listOf(afkSub),
        )
        val game = channel(
            id = 1,
            name = "Gaming",
            parentId = 0,
            subchannelUserCount = 2,
            isCurrent = true,
            isPinned = true,
            users = listOf(user(1, "Alice", 1), user(2, "Bob", 1)),
        )
        return channel(
            id = 0,
            name = "Root",
            parentId = null,
            subchannelUserCount = 2,
            users = listOf(user(3, "Admin", 0)),
            subchannels = listOf(game, emptyAfk),
        )
    }

    @Test
    fun `flattens occupied channels expanded and collapses empty subtrees by default`() {
        val nodes = ChannelTreeBuilder.buildFlatList(
            root = sampleTree(),
            expandedOverrides = emptyMap(),
            pinnedOnly = false,
            pinnedIds = emptySet(),
        )
        val summary = nodes.map {
            when (it) {
                is ChannelTreeNode.ChannelNode -> "C:${it.channel.name}:d${it.depth}:exp=${it.isExpanded}"
                is ChannelTreeNode.UserNode -> "U:${it.user.name}:d${it.depth}"
            }
        }
        assertEquals(
            listOf(
                "C:Root:d0:exp=true",
                "U:Admin:d0",
                "C:Gaming:d1:exp=true",
                "U:Alice:d1",
                "U:Bob:d1",
                "C:AFK:d1:exp=false",
            ),
            summary,
        )
    }

    @Test
    fun `explicit expand and collapse overrides take precedence`() {
        val nodes = ChannelTreeBuilder.buildFlatList(
            root = sampleTree(),
            expandedOverrides = mapOf(1 to false, 2 to true),
            pinnedOnly = false,
            pinnedIds = emptySet(),
        )
        val gamingNode = nodes.filterIsInstance<ChannelTreeNode.ChannelNode>().first { it.channel.id == 1 }
        val afkNode = nodes.filterIsInstance<ChannelTreeNode.ChannelNode>().first { it.channel.id == 2 }
        assertFalse(gamingNode.isExpanded)
        assertTrue(afkNode.isExpanded)
        assertTrue(nodes.any { it is ChannelTreeNode.ChannelNode && it.channel.id == 3 && it.depth == 2 })
    }

    @Test
    fun `pinned mode uses pinned channels as roots at depth 0`() {
        val nodes = ChannelTreeBuilder.buildFlatList(
            root = sampleTree(),
            expandedOverrides = emptyMap(),
            pinnedOnly = true,
            pinnedIds = setOf(1),
        )
        val gaming = nodes.first() as ChannelTreeNode.ChannelNode
        assertEquals(1, gaming.channel.id)
        assertEquals(0, gaming.depth)
        assertEquals(3, nodes.size)
    }

    @Test
    fun `search query filters channels and users case insensitively with ancestor chain`() {
        val nodes = ChannelTreeBuilder.buildFlatList(
            root = sampleTree(),
            expandedOverrides = emptyMap(),
            pinnedOnly = false,
            pinnedIds = emptySet(),
            searchQuery = "deep",
        )
        val ids = nodes.filterIsInstance<ChannelTreeNode.ChannelNode>().map { it.channel.id }
        assertEquals(listOf(0, 2, 3), ids)

        val userNodes = ChannelTreeBuilder.buildFlatList(
            root = sampleTree(),
            expandedOverrides = emptyMap(),
            pinnedOnly = false,
            pinnedIds = emptySet(),
            searchQuery = "bob",
        )
        assertEquals(listOf(0, 1), userNodes.filterIsInstance<ChannelTreeNode.ChannelNode>().map { it.channel.id })
        assertEquals(listOf("Bob"), userNodes.filterIsInstance<ChannelTreeNode.UserNode>().map { it.user.name })
    }
}
