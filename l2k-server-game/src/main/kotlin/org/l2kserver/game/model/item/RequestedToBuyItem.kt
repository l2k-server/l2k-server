package org.l2kserver.game.model.item

/**
 * Item, requested to buy in private store (buy)
 */
data class RequestedToBuyItem(
    val templateId: Int,
    val enchantLevel: Int,
    val amount: Int,
    val price: Int
) {
    init {
        require(amount > 0) { "Amount of item in private store must be greater than 0!" }
        require(price >= 0) { "Price of item in private store must be greater or equal 0!" }
    }
}
