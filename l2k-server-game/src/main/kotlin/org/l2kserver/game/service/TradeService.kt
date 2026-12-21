package org.l2kserver.game.service

import io.github.oshai.kotlinlogging.KotlinLogging
import org.l2kserver.game.handler.dto.request.TradeApproveRequest
import org.l2kserver.game.handler.dto.request.TradeConfirmRequest
import org.l2kserver.game.handler.dto.request.TradeRequest
import org.l2kserver.game.handler.dto.response.ActionFailedResponse
import org.l2kserver.game.handler.dto.response.SystemMessageResponse
import org.l2kserver.game.handler.dto.response.TradeFinishedResponse
import org.l2kserver.game.handler.dto.response.TradePartnerConfirmed
import org.l2kserver.game.handler.dto.response.TradeRequestResponse
import org.l2kserver.game.handler.dto.response.TradeStartResponse
import org.l2kserver.game.model.actor.character.PlayerCharacterInstance
import org.l2kserver.game.model.item.canBeExchanged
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
    private val lockService: KeyedLockService
) : AbstractService()  {

    override val log = KotlinLogging.logger(javaClass.name)

    /** Every second checks for outdated trade sessions and cancels them */
    @EventListener(ApplicationReadyEvent::class)
    fun init(): Unit = asyncTaskService.launchRepeated(
        "OUTDATED_TRADES_TASK", CANCEL_OUTDATED_TRADES_LAUNCH_DELAY
    ) {
        val now = Instant.now()
        tradeSessionStorage.filter { it.expiresAt <= now }.forEach { session ->
            lockService.withLock(session.initiatorId, session.targetId) {
                val current = tradeSessionStorage.findByCharacterIdOrNull(session.initiatorId)
                if (current != null && current.expiresAt <= Instant.now()) cancelTrade(current)
            }
        }
    }

    /** Start exchanging with [TradeRequest.targetId] */
    suspend fun requestExchange(request: TradeRequest) {
        val initiator = gameWorld.findCharacterById(sessionContext().getCharacterId())
        val target = gameWorld.findCharacterByIdOrNull(request.targetId)
        log.debug { "Player '$initiator' requested to start trading with '${target}'" }

        if (target == null || target.id == initiator.id) {
            send { SystemMessageResponse.IncorrectTarget }
            return
        }

        lockService.withLock(initiator.id, target.id) {
            when {
                tradeSessionStorage.isExchanging(initiator.id) -> {
                    send { SystemMessageResponse.YouAreAlreadyTrading }
                    return@withLock
                }
                tradeSessionStorage.isExchanging(target.id) -> {
                    send { SystemMessageResponse.IsBusy(target.name) }
                    return@withLock
                }
                else -> {
                    tradeSessionStorage.save(TradeSession(initiator, target))
                    sendTo(target.id) { TradeRequestResponse(initiator.id) }
                    send { SystemMessageResponse.YouHaveRequestedTrade(target.name) }
                }
            }
        }
    }
    /** Approves trade session  */
    suspend fun approveTrade(request: TradeApproveRequest) {
        val characterId = sessionContext().getCharacterId()
        val character = gameWorld.findCharacterById(characterId)
        val session = tradeSessionStorage.findByCharacterIdOrNull(characterId)
        if (session == null || session.initiatorId == characterId) {
            send { ActionFailedResponse }
            return
        }

        lockService.withLock(session.initiatorId, session.targetId) {
            val current = tradeSessionStorage.findByCharacterIdOrNull(characterId)
            if (current == null || current.initiatorId != session.initiatorId) {
                send { ActionFailedResponse }
                return@withLock
            }
            if (request.approved) beginTrade(current)
            else cancelTrade(current, character)
        }
    }

    suspend fun confirmTrade(request: TradeConfirmRequest) {
        val characterId = sessionContext().getCharacterId()
        val character = gameWorld.findCharacterById(characterId)
        val session = tradeSessionStorage.findByCharacterIdOrNull(characterId)
        if (session == null) {
            log.warn { "$character requested to confirm trade, but is not trading!" }
            send { ActionFailedResponse }
            return
        }

        lockService.withLock(session.initiatorId, session.targetId) {
            val current = tradeSessionStorage.findByCharacterIdOrNull(characterId) ?: run {
                send { ActionFailedResponse }
                return@withLock
            }

            if (!request.confirmed) {
                cancelTrade(current, character)
                return@withLock
            }

            val updated = current.toConfirmed(character)
            tradeSessionStorage.save(updated)

            if (characterId == current.initiatorId) sendTo(current.targetId) { TradePartnerConfirmed }
            else sendTo(current.initiatorId) { TradePartnerConfirmed }

            val confirmed = SystemMessageResponse.ConfirmedTrade(character.name)
            sendTo(current.initiatorId) { confirmed }
            sendTo(current.targetId) { confirmed }

            if (updated.targetConfirmed && updated.initiatorConfirmed) proceedTrade(updated)
        }
    }

    suspend fun cancelTrade(cancelledBy: PlayerCharacterInstance) {
        val session = tradeSessionStorage.findByCharacterIdOrNull(cancelledBy.id) ?: return

        lockService.withLock(session.initiatorId, session.targetId) {
            val current = tradeSessionStorage.findByCharacterIdOrNull(cancelledBy.id)
            if (current != null) cancelTrade(current, cancelledBy)
        }
    }

    private suspend fun beginTrade(tradeSession: TradeSession) {
        tradeSessionStorage.save(tradeSession.copy(expiresAt = Instant.MAX))
        val initiator = gameWorld.findCharacterById(tradeSession.initiatorId)
        val target = gameWorld.findCharacterById(tradeSession.targetId)

        sendTo(initiator.id) { SystemMessageResponse.YouBeginTrading(target.name) }
        sendTo(initiator.id) {
            TradeStartResponse(target.id, initiator.inventory.filter { it.canBeExchanged })
        }

        sendTo(target.id) { SystemMessageResponse.YouBeginTrading(initiator.name) }
        sendTo(target.id) {
            TradeStartResponse(initiator.id, target.inventory.filter { it.canBeExchanged })
        }
    }

    private suspend fun cancelTrade(session: TradeSession, cancelledBy: PlayerCharacterInstance? = null) {
        log.debug { "Player ${cancelledBy?.name ?: session.targetName} has cancelled trade " +
                "of ${session.initiatorName} and ${session.targetName}" }

        tradeSessionStorage.remove(session)

        sendTo(session.initiatorId) { TradeFinishedResponse }
        sendTo(session.targetId) { TradeFinishedResponse }

        if (cancelledBy == null) sendTo(session.initiatorId) {
            SystemMessageResponse.DeniedTradeRequest(session.targetName)
        }
        else with(SystemMessageResponse.CancelledTrade(cancelledBy.name)) {
            sendTo(session.initiatorId) { this }
            sendTo(session.targetId) { this }
        }
    }

    private suspend fun proceedTrade(tradeSession: TradeSession) {
        //TODO l2kserver-#16 transfer items
        val message1 = SystemMessageResponse.CancelledTrade("SYSTEM")
        val message2 = SystemMessageResponse("Trading is not implemented yet")

        sendTo(tradeSession.initiatorId) { message1 }
        sendTo(tradeSession.targetId) { message1 }
        sendTo(tradeSession.initiatorId) { message2 }
        sendTo(tradeSession.targetId) { message2 }

        sendTo(tradeSession.initiatorId) { TradeFinishedResponse }
        sendTo(tradeSession.targetId) { TradeFinishedResponse }

        tradeSessionStorage.remove(tradeSession)
    }
}
