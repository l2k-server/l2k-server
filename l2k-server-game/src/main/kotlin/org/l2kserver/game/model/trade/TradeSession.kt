package org.l2kserver.game.model.trade

import org.l2kserver.game.model.actor.character.PlayerCharacterInstance
import org.l2kserver.game.model.item.ItemInstance
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * Players' exchanging session
 *
 * @property initiatorId ID of player, who requested trade
 * @property initiatorName Name of player, who requested trade
 * @property targetId ID of player, with whom the trade was requested
 * @property targetName Name of player, with whom the trade was requested
 */
class TradeSession(
    val initiatorId: Int,
    val initiatorName: String,
    val targetId: Int,
    val targetName: String,
) {
    val initiatorItems: MutableMap<Int, Int> = ConcurrentHashMap() // itemId to amount
    val targetItems: MutableMap<Int, Int> = ConcurrentHashMap() // itemId to amount

    @Volatile var initiatorConfirmed: Boolean = false
    @Volatile var targetConfirmed: Boolean = false
    @Volatile var expiresAt: Instant = Instant.now().plusSeconds(REQUEST_TIMEOUT_SECONDS)

    constructor(initiator: PlayerCharacterInstance, target: PlayerCharacterInstance): this(
        initiatorId = initiator.id,
        initiatorName = initiator.name,
        targetId = target.id,
        targetName = target.name
    )

    companion object {
        const val REQUEST_TIMEOUT_SECONDS = 10L
    }

    fun confirm(by: PlayerCharacterInstance) = when (by.id) {
        initiatorId -> initiatorConfirmed = true
        targetId -> targetConfirmed = true
        else -> error("$by is not participant of trade session $this!!!")
    }

    fun addItem(item: ItemInstance, amount: Int) = when (item.ownerId) {
        initiatorId -> initiatorItems[item.id] = amount
        targetId -> targetItems[item.id] = amount
        else -> error("$item of ${item.ownerId} cannot be traded between $initiatorName and $targetName! " +
                "Someone has broken trade session?")
    }

    override fun toString() = "TradeSession(" +
            "initiatorId=$initiatorId, " +
            "initiatorName='$initiatorName', " +
            "targetId=$targetId, " +
            "targetName='$targetName', " +
            "initiatorItems=$initiatorItems, " +
            "targetItems=$targetItems, " +
            "initiatorConfirmed=$initiatorConfirmed, " +
            "targetConfirmed=$targetConfirmed, " +
            "expiresAt=$expiresAt)"
}
