package org.l2kserver.game.handler.dto.request

import java.nio.ByteBuffer
import org.l2kserver.game.extensions.getUByte
import org.l2kserver.game.extensions.getUShort
import org.l2kserver.game.extensions.littleEndianByteBuffer

/**
 * Adding a new packet:
 *  1. Implement [RequestPacket] for the packet itself.
 *  2. Provide a [RequestPacket.Factory] implementation on the packet's companion object.
 *  3. Keep [RequestPacket.Factory.requestPacketId] unique across all factories.
 *  4. For extended packets (ID 208), use [ExtendedRequestPacket.Factory] and
 *     [ExtendedRequestPacket.Factory.extendedRequestPacketId] instead.
 *
 * Factories that are not objects or do not implement the [RequestPacket.Factory] interface will be ignored!
 */
sealed interface RequestPacket {

    sealed interface Factory {
        val requestPacketId: UByte
        fun fromBytes(data: ByteBuffer): RequestPacket
    }

    companion object {
        private val factories = run {
            val factoryInstances = Factory::class.sealedSubclasses.mapNotNull { it.objectInstance }
            val set = mutableSetOf<UByte>()

            val nonUnique = factoryInstances.filter { !set.add(it.requestPacketId) }
            require(nonUnique.isEmpty()) {
                "Requests \n ${nonUnique.joinToString(",\n")} have non unique IDs!"
            }

            factoryInstances
        }.associateBy { it.requestPacketId }

        fun fromBytes(data: ByteArray): RequestPacket {
            val buffer = littleEndianByteBuffer(data)
            val requestPacketId = buffer.getUByte()

            return requireNotNull(factories[requestPacketId]?.fromBytes(buffer)) {
                "Unknown packet type '$requestPacketId'"
            }
        }
    }
}

sealed interface ExtendedRequestPacket: RequestPacket {

    sealed interface Factory {
        val extendedRequestPacketId: UShort
        fun fromBytes(data: ByteBuffer): ExtendedRequestPacket
    }

    companion object: RequestPacket.Factory {
        override val requestPacketId: UByte = 208u

        private val factories = run {
            val factoryInstances = Factory::class.sealedSubclasses.mapNotNull { it.objectInstance }
            val set = mutableSetOf<UShort>()

            val nonUnique = factoryInstances.filter { !set.add(it.extendedRequestPacketId) }
            require(nonUnique.isEmpty()) {
                "Extended requests \n ${nonUnique.joinToString(",\n")} have non unique IDs!"
            }

            factoryInstances
        }.associateBy { it.extendedRequestPacketId }

        override fun fromBytes(data: ByteBuffer): ExtendedRequestPacket {
            val extendedPacketRequestId = data.getUShort()
            return requireNotNull(factories[extendedPacketRequestId]?.fromBytes(data)) {
                "Unknown extended packet type '$extendedPacketRequestId'"
            }
        }
    }
}
