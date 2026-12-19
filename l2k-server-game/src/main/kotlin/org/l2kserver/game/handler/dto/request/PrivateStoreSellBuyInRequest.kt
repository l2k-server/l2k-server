package org.l2kserver.game.handler.dto.request

import org.l2kserver.game.model.item.RequestedToSellItem
import java.nio.ByteBuffer

/**
 * Request to buy [items] in [storeOwnerId]'s private store (sell)
 */
data class PrivateStoreSellBuyInRequest(val storeOwnerId: Int, val items: List<RequestedToSellItem>): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 121u

        override fun fromBytes(data: ByteBuffer): PrivateStoreSellBuyInRequest {
            val sellerId = data.getInt()
            val itemsAmount = data.getInt()

            val items = List(itemsAmount) {
                RequestedToSellItem(
                    itemId = data.getInt(),
                    amount = data.getInt(),
                    price = data.getInt()
                )
            }

            return PrivateStoreSellBuyInRequest(sellerId, items)
        }
    }
}
