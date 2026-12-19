package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer
import org.l2kserver.game.model.actor.position.Heading
import org.l2kserver.game.model.actor.position.Position

/**
 * Request to validate character's position
 *
 * @property position Position at client side
 * @property heading Heading at client side
 */
data class ValidatePositionRequest(val position: Position, val heading: Heading): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 72u

        override fun fromBytes(data: ByteBuffer) = ValidatePositionRequest(
            position = Position(data.getInt(),data.getInt(),data.getInt()),
            heading = Heading(data.getInt())
        )
    }
}
