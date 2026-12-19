package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer
import org.l2kserver.game.model.actor.position.Position

/**
 * Request to drop item on the ground
 *
 * @property itemId Identifier of item to drop
 * @property amount How many items should be dropped (from stack)
 * @property position Where this item should be dropped
 */
data class DropItemRequest(
    val itemId: Int,
    val amount: Int,
    val position: Position
): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 18u

        override fun fromBytes(data: ByteBuffer) = DropItemRequest(
            itemId = data.getInt(),
            amount = data.getInt(),
            position = Position(
                data.getInt(),
                data.getInt(),
                data.getInt()
            )
        )
    }

    init {
        require(amount > 0) { "Items amount should be more than zero" }
    }
}
