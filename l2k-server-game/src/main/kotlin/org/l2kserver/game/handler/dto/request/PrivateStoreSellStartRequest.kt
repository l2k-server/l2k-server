package org.l2kserver.game.handler.dto.request

import org.l2kserver.game.model.item.RequestedToSellItem
import java.nio.ByteBuffer

/**
 * Request to start private store (sell)
 *
 * @property packageSale If true, only full stacks of items can be sold
 * @property items Items to cell
 */
data class PrivateStoreSellStartRequest(
    val packageSale: Boolean,
    val items: List<RequestedToSellItem>
) : RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 116u

        override fun fromBytes(data: ByteBuffer): RequestPacket {
            val packageSell = data.getInt() == 1
            val slotsAmount = data.getInt()

            require(slotsAmount > 0) { "Private store (sell) slots amount must not be negative!" }

            val items: List<RequestedToSellItem> =
                if (slotsAmount * Int.SIZE_BYTES * 3 != data.remaining()) emptyList()
                else List(slotsAmount) {
                    RequestedToSellItem(
                        itemId = data.getInt(),
                        amount = data.getInt(),
                        price = data.getInt()
                    )
                }

            return PrivateStoreSellStartRequest(packageSell, items)
        }
    }
}
