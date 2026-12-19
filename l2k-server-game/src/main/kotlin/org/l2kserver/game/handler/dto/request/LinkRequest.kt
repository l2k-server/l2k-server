package org.l2kserver.game.handler.dto.request

import org.l2kserver.game.extensions.getUTF16String
import java.nio.ByteBuffer

/**
 * Request to handle some action, mentioned in NpcChatWindow link
 */
data class LinkRequest(val link: String): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 32u
        override fun fromBytes(data: ByteBuffer) = LinkRequest(link = data.getUTF16String())
    }
}
