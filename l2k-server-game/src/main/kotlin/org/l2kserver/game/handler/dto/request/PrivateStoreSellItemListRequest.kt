package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to get list of items, suitable for selling in private store.
 * This packet is sent when player clicks "Private Store - Sell" action button
 */
data object PrivateStoreSellItemListRequest: RequestPacket {

    object Factory: RequestPacket.Factory {
        override val requestPacketId: UByte = 115u
        override fun fromBytes(data: ByteBuffer) = PrivateStoreSellItemListRequest
    }
}
