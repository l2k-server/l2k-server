package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer

/**
 * Request to respawn dead character
 *
 * @property respawnAt Where should be this character respawned
 */
data class RespawnRequest(val respawnAt: RespawnAt): RequestPacket {

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 109u
        override fun fromBytes(data: ByteBuffer) = RespawnRequest(RespawnAt.getRespawnPointById(data.getInt()))
    }
}

enum class RespawnAt {
    VILLAGE,
    CLAN_HALL,
    CASTLE,
    SIEGE_HEADQUARTERS,
    FIXED,
    JAIL;

    companion object {

        @Suppress("MagicNumber")
        fun getRespawnPointById(pointId: Int) = when(pointId) {
            0 -> VILLAGE
            1 -> CLAN_HALL
            2 -> CASTLE
            3 -> SIEGE_HEADQUARTERS
            4 -> FIXED

            else -> JAIL
        }
    }
}
