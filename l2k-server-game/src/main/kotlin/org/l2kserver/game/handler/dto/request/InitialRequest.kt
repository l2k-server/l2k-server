package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

data class InitialRequest(
    val protocolVersion: Int
): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 0u
        //Initial request has more data but it is unused
        override fun fromBytes(data: ByteBuffer) = InitialRequest(protocolVersion = data.getInt())
    }

}
