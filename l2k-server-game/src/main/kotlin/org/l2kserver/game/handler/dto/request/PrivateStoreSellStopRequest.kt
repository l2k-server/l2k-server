package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to stop private store (sell)
 */
object PrivateStoreSellStopRequest: RequestPacket {

    object Factory: RequestPacket.Factory {
        override val requestPacketId: UByte = 118u
        override fun fromBytes(data: ByteBuffer) = PrivateStoreSellStopRequest
    }
}
