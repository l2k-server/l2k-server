package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to show map
 */
data object ShowMapRequest: RequestPacket {

    object Factory: RequestPacket.Factory {
        override val requestPacketId: UByte = 205u
        override fun fromBytes(data: ByteBuffer) = ShowMapRequest
    }
}
