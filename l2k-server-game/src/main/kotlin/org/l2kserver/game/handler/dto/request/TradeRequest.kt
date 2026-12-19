package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to start exchanging with other character
 *
 * @property targetId Identifier of actor to exchange with
 */
data class TradeRequest(val targetId: Int): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 21u
        override fun fromBytes(data: ByteBuffer) = TradeRequest(targetId = data.getInt())
    }
}
