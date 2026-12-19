package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

data object ManorListRequest: ExtendedRequestPacket {

    object Factory: ExtendedRequestPacket.Factory {
        override val extendedRequestPacketId: UShort = 8u
        override fun fromBytes(data: ByteBuffer) = ManorListRequest
    }
}
