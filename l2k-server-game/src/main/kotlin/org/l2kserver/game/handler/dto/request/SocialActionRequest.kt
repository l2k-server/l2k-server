package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer
import org.l2kserver.game.model.SocialAction

/**
 * Request to perform social action - greetings, dancing, etc.
 */
data class SocialActionRequest(
    val socialAction: SocialAction
): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 27u
        override fun fromBytes(data: ByteBuffer) = SocialActionRequest(SocialAction.byId(data.getInt()))
    }
}

