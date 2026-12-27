package org.l2kserver.game.handler.dto.response

import org.l2kserver.game.extensions.littleEndianByteArray
import org.l2kserver.game.extensions.putUByte
import org.l2kserver.game.model.item.ItemInstance

private const val TRADE_ITEM_ADDED_BY_SELF_PACKET_ID: UByte = 0x20u
private const val TRADE_ITEM_ADDED_BY_PARTNER_PACKET_ID: UByte = 0x21u

sealed interface TradeItemAdded: ResponsePacket {

    data class BySelf(val item: ItemInstance, val amount: Int): TradeItemAdded {

        override val data: ByteArray = littleEndianByteArray {
            putUByte(TRADE_ITEM_ADDED_BY_SELF_PACKET_ID)
            putShort(1) //item positions amount

            putShort(item.category.id.toShort())
            putInt(item.id)
            putInt(item.templateId)
            putInt(amount)
            putShort(item.popUpHintType.id.toShort())
            putShort(0)
            putInt(item.type.availableSlots.firstOrNull()?.id ?: 0)
            putShort(item.enchantLevel.toShort())
            putShort(0)
            putShort(0)
        }
    }

    data class ByPartner(val item: ItemInstance, val amount: Int): TradeItemAdded {

        override val data: ByteArray = littleEndianByteArray {
            putUByte(TRADE_ITEM_ADDED_BY_PARTNER_PACKET_ID)
            putShort(1) //item positions amount

            putShort(item.category.id.toShort())
            putInt(item.id)
            putInt(item.templateId)
            putInt(amount)
            putShort(item.popUpHintType.id.toShort())
            putShort(0)
            putInt(item.type.availableSlots.firstOrNull()?.id ?: 0)
            putShort(item.enchantLevel.toShort())
            putShort(0)
            putShort(0)
        }
    }
}
