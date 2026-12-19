package org.l2kserver.game.handler.dto.request

import org.l2kserver.game.model.item.RequestedToSellToPrivateStoreItem
import java.nio.ByteBuffer

/**
 * Request to sell [items] to [storeOwnerId]'s private store (buy)
 */
data class PrivateStoreBuySellToRequest(
    val storeOwnerId: Int,
    val items: List<RequestedToSellToPrivateStoreItem>
): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 150u

        override fun fromBytes(data: ByteBuffer): RequestPacket {
            val ownerId = data.getInt()

            val itemSize = data.getInt()
            val items = List(itemSize) {
                RequestedToSellToPrivateStoreItem(
                    itemId = data.getInt(),
                    templateId = data.getInt(),
                    enchantLevel = data.getInt(),
                    amount = data.getInt(),
                    price = data.getInt()
                )
            }

            return PrivateStoreBuySellToRequest(ownerId, items)
        }
    }
}
