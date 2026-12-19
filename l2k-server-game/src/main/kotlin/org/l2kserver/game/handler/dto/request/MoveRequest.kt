package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer
import org.l2kserver.game.model.actor.position.Position

/**
 * Request to move character
 *
 * @property targetPosition Requested position to move to
 * @property characterPosition Current character position at client side
 * @property byMouse true if player moved by mouse, else if not
 */
data class MoveRequest(
    val targetPosition: Position,
    val characterPosition: Position,
    val byMouse: Boolean
): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 1u

        override fun fromBytes(data: ByteBuffer) = MoveRequest(
            targetPosition = Position(data.getInt(), data.getInt(), data.getInt()),
            characterPosition = Position(data.getInt(), data.getInt(),data.getInt()),
            byMouse = data.getInt() != 0
        )
    }
}
