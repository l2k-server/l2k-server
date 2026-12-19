package org.l2kserver.game.service

import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.l2kserver.game.handler.dto.request.TradeApproveRequest
import org.l2kserver.game.handler.dto.request.TradeRequest
import org.l2kserver.game.handler.dto.response.ActionFailedResponse
import org.l2kserver.game.handler.dto.response.SystemMessageResponse
import org.l2kserver.game.handler.dto.response.TradeRequestResponse
import org.l2kserver.game.model.actor.character.PlayerCharacterInstance
import org.l2kserver.game.model.trade.TradeSession
import org.l2kserver.game.network.session.send
import org.l2kserver.game.network.session.sendTo
import org.l2kserver.game.network.session.sessionContext
import org.l2kserver.game.state.GameWorld
import org.l2kserver.game.state.TradeSessionStorage
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Service
import java.time.Instant

private const val CANCEL_OUTDATED_TRADES_LAUNCH_DELAY = 1000L

@Service
class TradeService(
    override val gameWorld: GameWorld,
    private val asyncTaskService: AsyncTaskService,
    private val tradeSessionStorage: TradeSessionStorage,
) : AbstractService()  {

    override val log = KotlinLogging.logger(javaClass.name)

    /** Lock for exchange operations */
    private val exchangeMutex = Mutex()

    /** Every second checks for outdated trade sessions and cancels them */
    @EventListener(ApplicationReadyEvent::class)
    fun init(): Unit = asyncTaskService.launchRepeated(
        "OUTDATED_TRADES_TASK", CANCEL_OUTDATED_TRADES_LAUNCH_DELAY
    ) {
        exchangeMutex.withLock {
            tradeSessionStorage.filter { it.expiresAt <= Instant.now() }.forEach { cancelTrade(it) }
        }
    }

    /** Start exchanging with [TradeRequest.targetId] */
    suspend fun startExchanging(request: TradeRequest) {
        val initiator = gameWorld.findCharacterById(sessionContext().getCharacterId())
        val target = gameWorld.findCharacterByIdOrNull(request.targetId)
        log.debug { "Player '$initiator' requested to start trading with '${target}'" }

        exchangeMutex.withLock {
            when {
                tradeSessionStorage.isExchanging(initiator.id) -> {
                    send { SystemMessageResponse.YouAreAlreadyTrading }
                    return
                }
                target == null || target.id == initiator.id -> {
                    send { SystemMessageResponse.IncorrectTarget }
                    return
                }
                tradeSessionStorage.isExchanging(target.id) -> {
                    send { SystemMessageResponse.IsBusy(target.name) }
                    return
                }
                else -> {
                    tradeSessionStorage.save(TradeSession(initiator, target))
                    sendTo(target.id) { TradeRequestResponse(initiator.id) }
                    send { SystemMessageResponse.YouHaveRequestedTrade(target.name) }
                }
            }
        }
    }

    suspend fun approveTrade(request: TradeApproveRequest): Unit = exchangeMutex.withLock {
        val character = gameWorld.findCharacterById(sessionContext().getCharacterId())
        val tradeSession = tradeSessionStorage.findByCharacterIdOrNull(characterId = character.id) ?: run {
            send { ActionFailedResponse }
            return
        }

        if (tradeSession.initiatorId == character.id) {
            send { ActionFailedResponse }
            return
        }

        if (request.approved) {
            //TODO [l2kserver-#16] approve trade and open trade window
        }
        else cancelTrade(tradeSession, character)
    }

    private suspend fun cancelTrade(session: TradeSession, cancelledBy: PlayerCharacterInstance? = null) {
        log.debug { "Player ${cancelledBy?.name ?: session.targetName} has cancelled trade " +
                "of ${session.initiatorName} and ${session.targetName}" }

        tradeSessionStorage.remove(session)

        if (cancelledBy == null) sendTo(session.initiatorId) {
            SystemMessageResponse.DeniedTradeRequest(session.targetName)
        }
        else with(SystemMessageResponse.CancelledTrade(cancelledBy.name)) {
            sendTo(session.initiatorId) { this }
            sendTo(session.targetId) { this }
        }
    }
}
