/*
 * Copyright (C) 2014 Andrew Comminos
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.servers

import se.lublin.humla.model.Server
import java.nio.ByteBuffer

class ServerInfoResponse {
    val identifier: Long
    val version: Int
    val currentUsers: Int
    val maximumUsers: Int
    val allowedBandwidth: Int
    val latency: Int
    val server: Server?
    val isDummy: Boolean

    constructor(server: Server, response: ByteArray, latency: Int) {
        val buffer = ByteBuffer.wrap(response)
        this.version = buffer.int
        this.identifier = buffer.long
        this.currentUsers = buffer.int
        this.maximumUsers = buffer.int
        this.allowedBandwidth = buffer.int
        this.latency = latency
        this.server = server
        this.isDummy = false
    }

    constructor() {
        this.identifier = 0L
        this.version = 0
        this.currentUsers = 0
        this.maximumUsers = 0
        this.allowedBandwidth = 0
        this.latency = -1
        this.server = null
        this.isDummy = true
    }

    val versionString: String
        get() {
            val versionBytes = ByteBuffer.allocate(4).putInt(version).array()
            return String.format(
                "%d.%d.%d",
                versionBytes[1].toInt() and 0xFF,
                versionBytes[2].toInt() and 0xFF,
                versionBytes[3].toInt() and 0xFF,
            )
        }
}
