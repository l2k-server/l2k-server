package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer
import org.l2kserver.game.extensions.getBoolean
import org.l2kserver.game.model.actor.position.Position

/**
 * If player has no target selected, sets target to npc or player with targetId.
 * If targetId equals selected target id, applies an action on it (attack monster or talk to npc)
 *
 * @param targetId selected target id
 * @param position target's position
 * @param isForced set target force (for example, if target is dead)
 */
data class ActionRequest(
    val targetId: Int,
    val position: Position,
    val isForced: Boolean
): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 4u

        override fun fromBytes(data: ByteBuffer) = ActionRequest(
            targetId = data.getInt(),
            position = Position(
                data.getInt(),
                data.getInt(),
                data.getInt()
            ),
            isForced = data.getBoolean()
        )
    }
}
