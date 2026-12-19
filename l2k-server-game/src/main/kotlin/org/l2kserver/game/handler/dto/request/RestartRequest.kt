package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

data object RestartRequest: RequestPacket {

    @Suppress("unused")
    object Factory: RequestPacket.Factory {
        override val requestPacketId: UByte = 70u
        override fun fromBytes(data: ByteBuffer) = RestartRequest
    }

}
