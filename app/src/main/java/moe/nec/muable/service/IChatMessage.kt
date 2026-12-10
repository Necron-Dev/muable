/*
 * Copyright (C) 2015 Andrew Comminos
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.service

import se.lublin.humla.model.IMessage

sealed interface IChatMessage {
    val body: String
    val receivedTime: Long

    fun accept(visitor: Visitor)

    class TextMessage(val message: IMessage) : IChatMessage {
        override val body: String get() = message.message
        override val receivedTime: Long get() = message.receivedTime

        override fun accept(visitor: Visitor) = visitor.visit(this)
    }

    class InfoMessage(
        val type: Type,
        override val body: String,
    ) : IChatMessage {
        override val receivedTime: Long = System.currentTimeMillis()

        override fun accept(visitor: Visitor) = visitor.visit(this)

        enum class Type {
            INFO,
            WARNING,
            ERROR,
        }
    }

    interface Visitor {
        fun visit(message: TextMessage)
        fun visit(message: InfoMessage)
    }
}
