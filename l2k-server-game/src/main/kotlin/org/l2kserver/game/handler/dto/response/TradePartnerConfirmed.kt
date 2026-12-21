package org.l2kserver.game.handler.dto.response

import org.l2kserver.game.extensions.littleEndianByteArray
import org.l2kserver.game.extensions.putUByte

private const val TRADE_PARTNER_CONFIRMED_RESPONSE_PACKET_ID: UByte = 130u

/**
 * Notify player that his trade partner has confirmed trade
 *
 * Seems like interlude client ignores this :(
 */
data object TradePartnerConfirmed: ResponsePacket {

    override val data: ByteArray = littleEndianByteArray {
        putUByte(TRADE_PARTNER_CONFIRMED_RESPONSE_PACKET_ID)
    }
}
