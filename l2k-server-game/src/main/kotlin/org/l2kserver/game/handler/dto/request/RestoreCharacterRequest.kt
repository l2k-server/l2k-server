package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

data class RestoreCharacterRequest(
    val characterSlot: Int
): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 98u
        override fun fromBytes(data: ByteBuffer) = DeleteCharacterRequest(characterSlot = data.getInt())
    }

}
