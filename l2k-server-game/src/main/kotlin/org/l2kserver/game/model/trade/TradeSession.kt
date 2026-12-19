package org.l2kserver.game.model.trade

import org.l2kserver.game.model.actor.character.PlayerCharacterInstance
import java.time.Instant

enum class TradeStatus {

    /** Trading just started, waiting for target approval */
    PENDING,

    /** Target has approved trade request, trade window is shown to both players */
    ACCEPTED
}

/**
 * Players' exchanging session
 *
 * @property initiatorId ID of player, who requested trade
 * @property initiatorName Name of player, who requested trade
 * @property targetId ID of player, with whom the trade was requested
 * @property targetName Name of player, with whom the trade was requested
 * @property status Current status of trading process
 */
data class TradeSession(
    val initiatorId: Int,
    val initiatorName: String,
    val targetId: Int,
    val targetName: String,
    val status: TradeStatus = TradeStatus.PENDING,
    val initiatorItems: MutableSet<Int> = mutableSetOf(), // itemId
    val targetItems: MutableSet<Int> = mutableSetOf(),
    val initiatorConfirmed: Boolean = false,
    val targetConfirmed: Boolean = false,
    val expiresAt: Instant = Instant.now().plusSeconds(REQUEST_TIMEOUT_SECONDS)
) {

    constructor(initiator: PlayerCharacterInstance, target: PlayerCharacterInstance): this(
        initiatorId = initiator.id,
        initiatorName = initiator.name,
        targetId = target.id,
        targetName = target.name
    )

    companion object {
        const val REQUEST_TIMEOUT_SECONDS = 10L
    }
}
