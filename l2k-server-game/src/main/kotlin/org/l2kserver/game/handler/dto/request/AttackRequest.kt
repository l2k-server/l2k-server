package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer
import org.l2kserver.game.model.actor.position.Position

/**
 * Request to attack target with [targetId]
 * This request is sent by client when CTRL is pressed on attack action or left-click
 *
 * @property targetId Attacked actor id
 * @property attackerPosition Position of character, who performs attack
 */
data class AttackRequest(
    val targetId: Int,
    val attackerPosition: Position,
): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 10u

        override fun fromBytes(data: ByteBuffer) = AttackRequest(
            targetId = data.getInt(),
            attackerPosition = Position(
                data.getInt(),
                data.getInt(),
                data.getInt()
            )
        )
    }
}
