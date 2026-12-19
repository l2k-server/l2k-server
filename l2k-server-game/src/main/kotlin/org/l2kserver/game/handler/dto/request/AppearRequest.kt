package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/** Requests characterInfo after appearing (f.e. after teleporting) */
data object AppearRequest: RequestPacket {

    object Factory: RequestPacket.Factory {
        override val requestPacketId: UByte = 48u
        override fun fromBytes(data: ByteBuffer) = AppearRequest
    }
}
