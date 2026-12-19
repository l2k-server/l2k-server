package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

data object LogoutRequest: RequestPacket {

    @Suppress("unused")
    object Factory: RequestPacket.Factory {
        override val requestPacketId: UByte = 9u
        override fun fromBytes(data: ByteBuffer) = LogoutRequest
    }

}
