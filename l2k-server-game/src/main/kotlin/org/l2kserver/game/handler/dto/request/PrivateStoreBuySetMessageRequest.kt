package org.l2kserver.game.handler.dto.request

import org.l2kserver.game.extensions.getUTF16String
import java.nio.ByteBuffer

/**
 * Request to change message of private store (sell)
 *
 * @property message New private store (sell) message
 */
data class PrivateStoreBuySetMessageRequest(val message: String) : RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 148u
        override fun fromBytes(data: ByteBuffer) = PrivateStoreBuySetMessageRequest(message = data.getUTF16String())
    }
}
