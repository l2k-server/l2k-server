package org.l2kserver.game.handler.dto.response

import org.l2kserver.game.domain.ItemOperation
import org.l2kserver.game.extensions.littleEndianByteArray
import org.l2kserver.game.extensions.putUByte
import org.l2kserver.game.model.item.ItemInstance

private const val UPDATE_ITEM_RESPONSE_PACKET_ID: UByte = 39u

/**
 * Response to notify client about changes in inventory
 *
 * @property operations List of item updates
 */
data class UpdateItemsResponse (val operations: MutableList<ItemOperation> = ArrayList()): ResponsePacket {
    constructor(): this(ArrayList())

    fun wasAdded(item: ItemInstance): UpdateItemsResponse {
        operations.add(ItemOperation.ADD(item))
        return this
    }

    fun wasModified(item: ItemInstance): UpdateItemsResponse {
        operations.add(ItemOperation.MODIFY(item))
        return this
    }

    fun wasDeleted(item: ItemInstance): UpdateItemsResponse {
        operations.add(ItemOperation.REMOVE(item))
        return this
    }

    operator fun plus(other: UpdateItemsResponse): UpdateItemsResponse {
        this.operations.addAll(other.operations)
        return this
    }

    fun addAll(operations: List<ItemOperation.MODIFY>): UpdateItemsResponse {
        this.operations.addAll(operations)
        return this
    }

    override val data get() = littleEndianByteArray {
        putUByte(UPDATE_ITEM_RESPONSE_PACKET_ID)
        putShort(operations.size.toShort())

        operations.forEach {
            putShort(it.operationId)
            putShort(it.item.category.id)
            putInt(it.item.id)
            putInt(it.item.templateId)
            putInt(it.item.amount)
            putShort(it.item.popUpHintType.id.toShort())
            putShort(0)
            putShort(if (it.item.isEquipped) 1 else 0)
            putInt(it.item.type.availableSlots.firstOrNull()?.id ?: 0)
            putShort(it.item.enchantLevel.toShort())
            putShort(0) // Custom Type 2 (?)
            putInt(it.item.augmentationId)
            putInt(0) //TODO Mana (of shadow item)
        }
    }
}
