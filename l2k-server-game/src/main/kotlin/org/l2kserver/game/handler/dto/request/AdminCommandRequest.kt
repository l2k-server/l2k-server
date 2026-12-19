package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer
import org.l2kserver.game.extensions.getUTF16String

/**
 * Request to execute admin command
 *
 * @property commandString Command string.
 *
 * @see org.l2kserver.game.model.command.AdminCommand
 */
data class AdminCommandRequest(val commandString: String): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 91u
        override fun fromBytes(data: ByteBuffer) = AdminCommandRequest(commandString = data.getUTF16String())
    }
}
