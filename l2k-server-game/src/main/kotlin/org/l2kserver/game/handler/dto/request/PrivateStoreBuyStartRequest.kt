package org.l2kserver.game.handler.dto.request

import org.l2kserver.game.model.item.RequestedToBuyItem
import java.nio.ByteBuffer

/**
 * Request to start handling private store (sell)
 *
 * @property items Items, requested to place to private store (buy)
 */
data class PrivateStoreBuyStartRequest(
    val items: List<RequestedToBuyItem>
): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 145u

        override fun fromBytes(data: ByteBuffer): RequestPacket {
            val size = data.getInt()

            return PrivateStoreBuyStartRequest(
                items = List(size) {
                    RequestedToBuyItem(
                        templateId = data.getInt(),
                        enchantLevel = data.getInt(),
                        amount = data.getInt(),
                        price = data.getInt()
                    )
                }
            )
        }
    }
}
