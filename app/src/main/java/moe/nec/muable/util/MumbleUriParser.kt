/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.util

import se.lublin.humla.Constants
import se.lublin.humla.model.Server
import java.net.MalformedURLException
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Pure Kotlin parser and formatter for Mumble URIs (`mumble://[user[:pass]@]host[:port][/channel][?query]`).
 */
data class ParsedMumbleUri(
    val host: String,
    val port: Int = Constants.DEFAULT_PORT,
    val username: String? = null,
    val password: String? = null,
    val channelPath: String? = null,
) {
    fun toServer(id: Long = -1L, name: String? = null): Server {
        return Server(id, name, host, port, username, password)
    }
}

object MumbleUriParser {
    private val SCHEME_PREFIX = "mumble://"

    @Throws(MalformedURLException::class)
    fun parse(rawUrl: String?): ParsedMumbleUri {
        if (rawUrl.isNullOrBlank() || !rawUrl.startsWith(SCHEME_PREFIX, ignoreCase = true)) {
            throw MalformedURLException("Invalid mumble URL: $rawUrl")
        }

        val withoutScheme = rawUrl.substring(SCHEME_PREFIX.length)
        val queryIdx = withoutScheme.indexOf('?')
        val beforeQuery = if (queryIdx >= 0) withoutScheme.substring(0, queryIdx) else withoutScheme

        val slashIdx = beforeQuery.indexOf('/')
        val authority = if (slashIdx >= 0) beforeQuery.substring(0, slashIdx) else beforeQuery
        val path = if (slashIdx >= 0 && slashIdx + 1 < beforeQuery.length) {
            decode(beforeQuery.substring(slashIdx + 1))
        } else {
            null
        }

        if (authority.isBlank()) {
            throw MalformedURLException("Missing host in mumble URL: $rawUrl")
        }

        val atIdx = authority.lastIndexOf('@')
        val userInfo: String?
        val hostPort: String
        if (atIdx >= 0) {
            userInfo = authority.substring(0, atIdx)
            hostPort = authority.substring(atIdx + 1)
        } else {
            userInfo = null
            hostPort = authority
        }

        var username: String? = null
        var password: String? = null
        if (!userInfo.isNullOrEmpty()) {
            val colonIdx = userInfo.indexOf(':')
            if (colonIdx >= 0) {
                val u = userInfo.substring(0, colonIdx)
                val p = userInfo.substring(colonIdx + 1)
                username = u.takeIf { it.isNotEmpty() }?.let(::decode)
                password = p.takeIf { it.isNotEmpty() }?.let(::decode)
            } else {
                username = decode(userInfo)
            }
        }

        val host: String
        var port = Constants.DEFAULT_PORT
        if (hostPort.startsWith("[")) {
            val closeBracket = hostPort.indexOf(']')
            if (closeBracket < 0) {
                throw MalformedURLException("Unclosed IPv6 bracket in $rawUrl")
            }
            host = hostPort.substring(1, closeBracket)
            val rest = hostPort.substring(closeBracket + 1)
            if (rest.startsWith(":")) {
                port = parsePort(rest.substring(1), rawUrl)
            } else if (rest.isNotEmpty()) {
                throw MalformedURLException("Unexpected suffix after IPv6 host in $rawUrl")
            }
        } else {
            val colonIdx = hostPort.lastIndexOf(':')
            if (colonIdx >= 0) {
                host = hostPort.substring(0, colonIdx)
                val portStr = hostPort.substring(colonIdx + 1)
                if (portStr.isNotEmpty()) {
                    port = parsePort(portStr, rawUrl)
                }
            } else {
                host = hostPort
            }
        }

        if (host.isBlank()) {
            throw MalformedURLException("Blank host in mumble URL: $rawUrl")
        }

        return ParsedMumbleUri(
            host = host,
            port = port,
            username = username,
            password = password,
            channelPath = path,
        )
    }

    fun formatShareUrl(server: Server): String {
        val rawHost = server.host.orEmpty().trim()
        val formattedHost = if (rawHost.contains(':') && !rawHost.startsWith("[")) {
            "[$rawHost]"
        } else {
            rawHost
        }
        val portPart = if (server.port == 0) "" else ":${server.port}"
        return "mumble://$formattedHost$portPart/"
    }

    fun formatFullUrl(
        host: String,
        port: Int = Constants.DEFAULT_PORT,
        username: String? = null,
        channelPath: String? = null,
    ): String {
        val encodedUser = username?.takeIf { it.isNotBlank() }?.let { "${encode(it)}@" }.orEmpty()
        val formattedHost = if (host.contains(':') && !host.startsWith("[")) "[$host]" else host
        val portPart = if (port > 0 && port != Constants.DEFAULT_PORT) ":$port" else ""
        val pathPart = channelPath?.takeIf { it.isNotBlank() }?.let { "/${encode(it)}" } ?: "/"
        return "mumble://$encodedUser$formattedHost$portPart$pathPart"
    }

    private fun parsePort(portStr: String, rawUrl: String): Int {
        val p = portStr.toIntOrNull() ?: throw MalformedURLException("Invalid port in $rawUrl")
        if (p !in 1..65535) throw MalformedURLException("Port out of range in $rawUrl")
        return p
    }

    private fun decode(value: String): String =
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
}
