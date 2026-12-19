package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

data object SkillListRequest: RequestPacket {

    object Factory: RequestPacket.Factory {
        override val requestPacketId: UByte = 63u
        override fun fromBytes(data: ByteBuffer) = SkillListRequest
    }
}
