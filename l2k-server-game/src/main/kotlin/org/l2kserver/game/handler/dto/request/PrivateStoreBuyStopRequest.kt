package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to stop private store (sell)
 */
data object PrivateStoreBuyStopRequest : RequestPacket {

    object Factory: RequestPacket.Factory {
        override val requestPacketId: UByte = 147u
        override fun fromBytes(data: ByteBuffer) = PrivateStoreBuyStopRequest
    }
}
