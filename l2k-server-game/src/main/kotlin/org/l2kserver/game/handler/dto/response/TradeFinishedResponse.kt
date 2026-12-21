package org.l2kserver.game.handler.dto.response

import org.l2kserver.game.extensions.littleEndianByteArray
import org.l2kserver.game.extensions.putUByte

private const val TRADE_FINISHED_RESPONSE_PACKET_ID: UByte = 34u

/** Notify client that trade is finished */
data object TradeFinishedResponse: ResponsePacket {

    override val data: ByteArray = littleEndianByteArray {
        putUByte(TRADE_FINISHED_RESPONSE_PACKET_ID)
        putInt(0)
    }
}
