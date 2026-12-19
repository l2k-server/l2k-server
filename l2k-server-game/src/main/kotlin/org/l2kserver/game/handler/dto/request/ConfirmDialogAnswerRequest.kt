package org.l2kserver.game.handler.dto.request

import org.l2kserver.game.handler.dto.response.ConfirmDialogResponse
import java.nio.ByteBuffer

sealed interface ConfirmDialogAnswerRequest: RequestPacket {

    data class Resurrection(val confirmed: Boolean): ConfirmDialogAnswerRequest

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 197u

        override fun fromBytes(data: ByteBuffer) = when (val requestId = data.getInt()) {
            ConfirmDialogResponse.Resurrection.REQUEST_ID -> Resurrection(data.getInt() > 0)
            else -> error("No confirm dialogue exists by id=$requestId")
        }
    }
}
