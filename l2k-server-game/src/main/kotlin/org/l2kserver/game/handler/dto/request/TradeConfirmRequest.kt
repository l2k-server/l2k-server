package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to finish trade session
 *
 * @property confirmed If true, character have give acceptance to complete trade. False - player has canceled trade
 */
data class TradeConfirmRequest(val confirmed: Boolean): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 23u
        override fun fromBytes(data: ByteBuffer) = TradeConfirmRequest(confirmed = data.getInt() > 0)
    }
}
