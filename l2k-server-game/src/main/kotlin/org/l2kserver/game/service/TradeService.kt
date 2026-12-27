package org.l2kserver.game.service

import io.github.oshai.kotlinlogging.KotlinLogging
import org.l2kserver.game.handler.dto.request.TradeAddItemRequest
import org.l2kserver.game.handler.dto.request.TradeApproveRequest
import org.l2kserver.game.handler.dto.request.TradeConfirmRequest
import org.l2kserver.game.handler.dto.request.TradeRequest
import org.l2kserver.game.handler.dto.response.ActionFailedResponse
import org.l2kserver.game.handler.dto.response.SystemMessageResponse
import org.l2kserver.game.handler.dto.response.TradeFinishedResponse
import org.l2kserver.game.handler.dto.response.TradeItemAdded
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
                //TODO Персонаж с приватным магазином так же не может открывать трейд!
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
        val character = gameWorld.findCharacterById(sessionContext().getCharacterId())

        withLockingTradeSessionOf(character) { session ->
            if (session.initiatorId == character.id) {
                send { ActionFailedResponse }
                return@withLockingTradeSessionOf
            }

            if (request.approved) beginTrade(session)
            else cancelTrade(session, character)
        }
    }

    suspend fun addItem(request: TradeAddItemRequest) {
        val character = gameWorld.findCharacterById(sessionContext().getCharacterId())
        withLockingTradeSessionOf(character) { session ->
            val item = character.inventory.findByIdOrNull(request.itemId) ?: run {
                log.warn { "$character tries to trade item that he does not own!" }
                send { SystemMessageResponse.NothingHappened }
                return@withLockingTradeSessionOf
            }

            if (request.amount > item.amount) {
                log.warn { "$character tries to trade more items than he has!" }
                send { SystemMessageResponse.NothingHappened }
                return@withLockingTradeSessionOf
            }

            if (!item.canBeExchanged) {
                log.warn { "$character tries to trade equipped or not exchangeable item!" }
                send { SystemMessageResponse.NothingHappened }
                return@withLockingTradeSessionOf
            }

            session.addItem(item, request.amount)
            val partnerId = if (session.initiatorId == character.id) session.targetId else session.initiatorId

            sendTo(character.id) { TradeItemAdded.BySelf(item, request.amount) }
            sendTo(partnerId) { TradeItemAdded.ByPartner(item, request.amount) }
        }
    }

    suspend fun confirmTrade(request: TradeConfirmRequest) {
        val character = gameWorld.findCharacterById(sessionContext().getCharacterId())

        withLockingTradeSessionOf(character) { session ->
            if (!request.confirmed) {
                cancelTrade(session, character)
                return@withLockingTradeSessionOf
            }

            session.confirm(character)

            if (character.id == session.initiatorId) sendTo(session.targetId) { TradePartnerConfirmed }
            else sendTo(session.initiatorId) { TradePartnerConfirmed }

            val confirmed = SystemMessageResponse.ConfirmedTrade(character.name)
            sendTo(session.initiatorId) { confirmed }
            sendTo(session.targetId) { confirmed }

            if (session.targetConfirmed && session.initiatorConfirmed) proceedTrade(session)
        }
    }

    /** Cancels trade of [cancelledBy]. If [cancelledBy] is not trading - does nothing */
    suspend fun cancelTradeIfTrading(cancelledBy: PlayerCharacterInstance) {
        val session = tradeSessionStorage.findByCharacterIdOrNull(cancelledBy.id) ?: return

        lockService.withLock(session.initiatorId, session.targetId) {
            tradeSessionStorage.findByCharacterIdOrNull(cancelledBy.id)?.let {
                cancelTrade(it, cancelledBy)
            }
        }
    }

    private suspend fun beginTrade(tradeSession: TradeSession) {
        tradeSession.expiresAt = Instant.MAX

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

    private suspend inline fun withLockingTradeSessionOf(
        character: PlayerCharacterInstance, crossinline block: suspend (TradeSession) -> Unit
    ) {
        val session = tradeSessionStorage.findByCharacterIdOrNull(character.id) ?: run {
            send { ActionFailedResponse }
            return
        }

        lockService.withLock(session.initiatorId, session.targetId) {
            val current = tradeSessionStorage.findByCharacterIdOrNull(character.id) ?: run {
                send { ActionFailedResponse }
                return@withLock
            }
            block(current)
        }
    }
}
