package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

data class SelectCharacterRequest(
    val characterSlot: Int
): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 13u
        override fun fromBytes(data: ByteBuffer) = SelectCharacterRequest(characterSlot = data.getInt())
    }

}
