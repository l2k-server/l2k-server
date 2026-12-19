package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to cancel current action
 */
//This packet contains 'unselect' Short value, that seems useless
data object CancelActionRequest: RequestPacket {

    object Factory: RequestPacket.Factory {
        override val requestPacketId: UByte = 55u
        override fun fromBytes(data: ByteBuffer) = CancelActionRequest
    }
}
