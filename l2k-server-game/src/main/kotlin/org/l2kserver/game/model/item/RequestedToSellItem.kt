package org.l2kserver.game.model.item

/**
 * Item to buy or sell in private store
 *
 * @property itemId Item to sell identifier
 * @property amount How many items should be sold
 * @property price Item price in private store
 */
//TODO Rename - too easy to mess up with RequestedToSellToPrivateStoreItem
data class RequestedToSellItem(
    val itemId: Int,
    val amount: Int,
    val price: Int
) {
    init {
        require(amount > 0) { "Amount of item in private store must be greater than 0!" }
        require(price >= 0) { "Price of item in private store must be greater or equal 0!" }
    }
}

data class RequestedToSellToPrivateStoreItem(
    val itemId: Int,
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
