package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to use skill
 *
 * @property skillId Used skill identifier
 * @property forced Is this skill forced to use (ctrl pressed)
 * @property holdPosition Do not move to target, if range is too far to use skill (shift pressed)
 */
data class UseSkillRequest(
    val skillId: Int,
    val forced: Boolean = false,
    val holdPosition: Boolean = false
): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 47u

        override fun fromBytes(data: ByteBuffer) = UseSkillRequest(
            skillId = data.getInt(),
            forced = data.getInt() != 0,
            holdPosition = data.get().toInt() != 0
        )
    }
}
