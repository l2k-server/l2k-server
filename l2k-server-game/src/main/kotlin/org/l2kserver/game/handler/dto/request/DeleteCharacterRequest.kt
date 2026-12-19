package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to delete a character
 *
 * @property characterSlot character index in player's account characters list
 */
data class DeleteCharacterRequest(
    val characterSlot: Int
): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 12u
        override fun fromBytes(data: ByteBuffer) = DeleteCharacterRequest(characterSlot = data.getInt())
    }

}
