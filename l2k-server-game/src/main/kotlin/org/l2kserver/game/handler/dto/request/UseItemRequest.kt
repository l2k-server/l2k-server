package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to use item
 *
 * @property itemId Identifier of item to use
 */
data class UseItemRequest(val itemId: Int): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 20u
        override fun fromBytes(data: ByteBuffer) = UseItemRequest(data.getInt())
    }
}
