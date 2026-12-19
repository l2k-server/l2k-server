package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to enable soulshot/spiritshot automatic usage
 *
 * @property ssTemplateId Soulshot item template identifier
 * @property enable If true - enable auto usage, false - disable
 */
data class AutoUseSsRequest(val ssTemplateId: Int, val enable: Boolean): ExtendedRequestPacket {

    companion object: ExtendedRequestPacket.Factory {
        override val extendedRequestPacketId: UShort = 5u
        override fun fromBytes(data: ByteBuffer) = AutoUseSsRequest(
            ssTemplateId = data.getInt(),
            enable = data.getInt() > 0
        )
    }
}
