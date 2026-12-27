package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to add item to trade window
 *
 * @property tradeId ¯\_(ツ)_/¯
 * @property itemId
 */
data class TradeAddItemRequest(
    val tradeId: Int,
    val itemId: Int,
    val amount: Int
): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 0x16u

        override fun fromBytes(data: ByteBuffer) = TradeAddItemRequest(
            tradeId = data.getInt(),
            itemId = data.getInt(),
            amount = data.getInt()
        )
    }
}
