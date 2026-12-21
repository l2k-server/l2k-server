package org.l2kserver.game.handler.dto.response

import org.l2kserver.game.extensions.littleEndianByteArray
import org.l2kserver.game.extensions.putUByte
import org.l2kserver.game.model.item.ItemInstance

private const val TRADE_START_RESPONSE_PACKET_ID: UByte = 30u

data class TradeStartResponse(
    val partnerId: Int,
    val itemsToExchange: List<ItemInstance>
): ResponsePacket {

    override val data: ByteArray = littleEndianByteArray {
        putUByte(TRADE_START_RESPONSE_PACKET_ID)
        putInt(partnerId)
        putShort(itemsToExchange.size.toShort())

        itemsToExchange.forEach { item ->
            putShort(item.category.id.toShort())
            putInt(item.id)
            putInt(item.templateId)
            putInt(item.amount)
            putShort(item.popUpHintType.id.toShort())
            putShort(0)
            putInt(item.type.availableSlots.firstOrNull()?.id ?: 0)
            putShort(item.enchantLevel.toShort())
            putShort(0)
            putShort(0)
        }
    }
}
