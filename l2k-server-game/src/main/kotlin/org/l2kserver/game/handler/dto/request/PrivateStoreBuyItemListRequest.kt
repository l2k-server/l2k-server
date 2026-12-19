package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to get items, that can be placed to private store (buy)
 */
data object PrivateStoreBuyItemListRequest: RequestPacket {

    object Factory: RequestPacket.Factory {
        override val requestPacketId: UByte = 144u
        override fun fromBytes(data: ByteBuffer) = PrivateStoreBuyItemListRequest
    }
}
