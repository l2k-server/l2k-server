package org.l2kserver.game.state

import org.l2kserver.game.model.trade.TradeSession
import org.springframework.stereotype.Component
import java.util.concurrent.ConcurrentHashMap

@Component
class TradeSessionStorage: Iterable<TradeSession> {
    // Trade sessions storage. Key - trade initiator id
    private val tradeSessions = ConcurrentHashMap<Int, TradeSession>()
    // Trade sessions storage. Key - trade target id
    private val tradeSessionsByTarget = ConcurrentHashMap<Int, TradeSession>()

    override fun iterator(): Iterator<TradeSession> = tradeSessions.values.iterator()

    fun save(tradeSession: TradeSession) {
        tradeSessions[tradeSession.initiatorId] = tradeSession
        tradeSessionsByTarget[tradeSession.targetId] = tradeSession
    }

    fun remove(tradeSession: TradeSession) {
        tradeSessions.remove(tradeSession.initiatorId)
        tradeSessionsByTarget.remove(tradeSession.targetId)
    }

    fun isExchanging(characterId: Int) =
        tradeSessions.containsKey(characterId) || tradeSessionsByTarget.containsKey(characterId)

    fun findByCharacterId(characterId: Int) = findByCharacterIdOrNull(characterId)
        ?: throw IllegalArgumentException("Character $characterId is not trading")

    fun findByCharacterIdOrNull(characterId: Int) = tradeSessions[characterId]
        ?: tradeSessionsByTarget[characterId]

}
