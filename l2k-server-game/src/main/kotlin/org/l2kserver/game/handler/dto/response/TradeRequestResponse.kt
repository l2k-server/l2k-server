package org.l2kserver.game.handler.dto.response

import org.l2kserver.game.extensions.littleEndianByteArray
import org.l2kserver.game.extensions.putUByte

private const val TRADE_REQUEST_RESPONSE_PACKET_ID: UByte = 94u

/**
 * Requests to start trading with [initiatorId]
 */
data class TradeRequestResponse(val initiatorId: Int): ResponsePacket {

    override val data: ByteArray = littleEndianByteArray {
        putUByte(TRADE_REQUEST_RESPONSE_PACKET_ID)
        putInt(initiatorId)
    }

}
