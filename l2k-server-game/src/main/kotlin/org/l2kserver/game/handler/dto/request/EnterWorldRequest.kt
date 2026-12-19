package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

data object EnterWorldRequest: RequestPacket {

    object Factory: RequestPacket.Factory {
        override val requestPacketId: UByte = 3u
        override fun fromBytes(data: ByteBuffer) = EnterWorldRequest
    }
}
