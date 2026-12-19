package org.l2kserver.game.handler.dto.request

import org.l2kserver.game.model.item.Slot
import java.nio.ByteBuffer

/**
 * Request to take off item, equipped at [slot]
 */
data class TakeOffItemRequest(val slot: Slot): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 17u
        override fun fromBytes(data: ByteBuffer) = TakeOffItemRequest(Slot.byId(data.getInt()))
    }
}
