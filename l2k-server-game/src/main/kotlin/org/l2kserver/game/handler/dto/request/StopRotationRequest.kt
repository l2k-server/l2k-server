package org.l2kserver.game.handler.dto.request

import org.l2kserver.game.model.actor.position.Heading
import java.nio.ByteBuffer

data class StopRotationRequest(val heading: Heading): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 75u

        override fun fromBytes(data: ByteBuffer) = StopRotationRequest(
            heading = Heading(data.getInt())
            //unknown = data.getInt()
        )
    }
}
