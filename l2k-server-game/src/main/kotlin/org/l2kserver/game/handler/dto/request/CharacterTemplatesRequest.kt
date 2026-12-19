package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

data object CharacterTemplatesRequest: RequestPacket {

    @Suppress("unused")
    object Factory: RequestPacket.Factory {
        override val requestPacketId: UByte = 14u
        override fun fromBytes(data: ByteBuffer) = CharacterTemplatesRequest
    }

}
