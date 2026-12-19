package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

data class EnchantRequest(val itemId: Int): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 88u
        override fun fromBytes(data: ByteBuffer) = EnchantRequest(itemId = data.getInt())
    }
}
