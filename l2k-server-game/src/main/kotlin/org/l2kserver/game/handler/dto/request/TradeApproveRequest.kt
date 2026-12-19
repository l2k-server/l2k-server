package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Answer for Trade request from trade target
 *
 * @property approved `true` if request was approved, `false` if rejected
 */
data class TradeApproveRequest(val approved: Boolean): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 68u
        override fun fromBytes(data: ByteBuffer) = TradeApproveRequest(approved = data.getInt() != 0)
    }
}
