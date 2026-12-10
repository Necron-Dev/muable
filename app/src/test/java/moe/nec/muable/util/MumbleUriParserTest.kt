/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import se.lublin.humla.Constants
import java.net.MalformedURLException

class MumbleUriParserTest {

    @Test
    fun `parses basic mumble host with default port`() {
        val parsed = MumbleUriParser.parse("mumble://example.org")
        assertEquals("example.org", parsed.host)
        assertEquals(Constants.DEFAULT_PORT, parsed.port)
        assertNull(parsed.username)
        assertNull(parsed.password)
        assertNull(parsed.channelPath)
    }

    @Test
    fun `parses user password port and encoded channel path`() {
        val parsed = MumbleUriParser.parse("mumble://alice%20w:s3cr3t@voice.example.org:64740/Lobby%20Room/Squad%20A?version=1.5.0")
        assertEquals("voice.example.org", parsed.host)
        assertEquals(64740, parsed.port)
        assertEquals("alice w", parsed.username)
        assertEquals("s3cr3t", parsed.password)
        assertEquals("Lobby Room/Squad A", parsed.channelPath)
    }

    @Test
    fun `parses bracketed ipv6 host and custom port`() {
        val parsed = MumbleUriParser.parse("mumble://bob@[2001:db8::1]:64739/General")
        assertEquals("2001:db8::1", parsed.host)
        assertEquals(64739, parsed.port)
        assertEquals("bob", parsed.username)
        assertEquals("General", parsed.channelPath)
    }

    @Test
    fun `formats share and full urls consistently`() {
        val url = MumbleUriParser.formatFullUrl(
            host = "2001:db8::1",
            port = 64740,
            username = "test user",
            channelPath = "Lounge",
        )
        assertEquals("mumble://test%20user@[2001:db8::1]:64740/Lounge", url)

        val reparsed = MumbleUriParser.parse(url)
        assertEquals("2001:db8::1", reparsed.host)
        assertEquals(64740, reparsed.port)
        assertEquals("test user", reparsed.username)
        assertEquals("Lounge", reparsed.channelPath)
    }

    @Test
    fun `rejects invalid scheme, blank host, or out of range port`() {
        assertThrows(MalformedURLException::class.java) {
            MumbleUriParser.parse("https://example.org")
        }
        assertThrows(MalformedURLException::class.java) {
            MumbleUriParser.parse("mumble:///channel")
        }
        assertThrows(MalformedURLException::class.java) {
            MumbleUriParser.parse("mumble://example.org:70000")
        }
        assertThrows(MalformedURLException::class.java) {
            MumbleUriParser.parse("mumble://[2001:db8::1/channel")
        }
    }
}
