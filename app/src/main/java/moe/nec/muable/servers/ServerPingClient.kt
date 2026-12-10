/*
 * Copyright (C) 2014 Andrew Comminos
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.servers

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import se.lublin.humla.model.Server
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer

object ServerPingClient {
    private const val TAG = "ServerPingClient"

    suspend fun ping(server: Server, timeoutMs: Int = 1200): ServerInfoResponse =
        withContext(Dispatchers.IO) {
            runCatching {
                val buffer = ByteBuffer.allocate(12).apply {
                    putInt(0)
                    putLong(server.id)
                }
                val address = InetAddress.getByName(server.srvHost)
                val requestPacket = DatagramPacket(buffer.array(), 12, address, server.srvPort)

                DatagramSocket().use { socket ->
                    socket.soTimeout = timeoutMs
                    socket.receiveBufferSize = 1024

                    val startNs = System.nanoTime()
                    socket.send(requestPacket)

                    val responseBuffer = ByteArray(24)
                    val responsePacket = DatagramPacket(responseBuffer, responseBuffer.size)
                    socket.receive(responsePacket)

                    val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt()
                    val response = ServerInfoResponse(server, responseBuffer, latencyMs)
                    Log.d(
                        TAG,
                        "Ping ${server.host}: v${response.versionString} ${response.currentUsers}/${response.maximumUsers} ${latencyMs}ms",
                    )
                    response
                }
            }.getOrElse {
                ServerInfoResponse()
            }
        }
}
