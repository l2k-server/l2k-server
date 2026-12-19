package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to delete item
 *
 * @property itemId Identifier of item to delete
 * @property amount How many items should be deleted
 */
data class DeleteItemRequest(val itemId: Int, val amount: Int): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 89u
        override fun fromBytes(data: ByteBuffer) = DeleteItemRequest(data.getInt(), data.getInt())
    }

    init {
        require(amount > 0) { "Items amount should be more than zero" }
    }
}
