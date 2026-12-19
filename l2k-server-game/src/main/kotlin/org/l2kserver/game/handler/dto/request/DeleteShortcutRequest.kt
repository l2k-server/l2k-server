package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to delete shortcut
 *
 * @property index Index of shortcut to delete
 */
data class DeleteShortcutRequest(val index: Int): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 53u
        override fun fromBytes(data: ByteBuffer) = DeleteShortcutRequest(index = data.getInt())
    }
}
