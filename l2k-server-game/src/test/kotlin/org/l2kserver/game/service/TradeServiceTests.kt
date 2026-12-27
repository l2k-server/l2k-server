package org.l2kserver.game.service

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.l2kserver.game.AbstractTests
import org.l2kserver.game.data.item.weapon.DemonSplinter
import org.l2kserver.game.data.item.weapon.HeavensDivider
import org.l2kserver.game.data.npc.FatDummyGremlin
import org.l2kserver.game.extensions.pullResponse
import org.l2kserver.game.extensions.toSpawnPosition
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
import org.l2kserver.game.model.actor.npc.NpcRegistry
import org.l2kserver.game.model.item.canBeExchanged
import org.l2kserver.game.model.trade.TradeSession
import org.l2kserver.game.network.session.sessionContextOf
import org.l2kserver.game.state.TradeSessionStorage
import org.springframework.beans.factory.annotation.Autowired
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.seconds

class TradeServiceTests @Autowired constructor(
    private val npcService: NpcService,
    private val tradeSessionStorage: TradeSessionStorage,
    private val tradeService: TradeService
): AbstractTests() {

    @Test
    fun shouldSendAlreadyTradingWhenInitiatorIsAlreadyExchanging() = runBlocking {
        //Create first character
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        //Create second character
        val secondCharacter = createTestCharacter(name = "Pafnutius")
        val secondContext = sessionContextOf(secondCharacter.id)!!
        //Create third character
        val thirdCharacter = createTestCharacter(name = "Prochor")
        val thirdContext = sessionContextOf(thirdCharacter.id)!!

        // given:
        // first and second are exchanging
        tradeSessionStorage.save(TradeSession(firstCharacter, secondCharacter))

        // when:
        withContext(firstContext) { tradeService.requestExchange(TradeRequest(thirdCharacter.id)) }

        // then:
        // Error is sent to initiator
        assertIs<SystemMessageResponse.YouAreAlreadyTrading>(firstContext.pullResponse())

        // Third and second are not disturbed :)
        delay(2.seconds)
        assertNull(secondContext.responseChannel.tryReceive().getOrNull())
        assertNull(thirdContext.responseChannel.tryReceive().getOrNull())
    }

    @Test
    fun shouldSendIncorrectTargetWhenTargetDoesNotExist(): Unit = runBlocking {
        //Create first character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        // when:
        withContext(context) { tradeService.requestExchange(TradeRequest(character.id + 1)) }

        // then:
        // Error is sent to initiator
        assertIs<SystemMessageResponse.IncorrectTarget>(context.pullResponse())
        assertFalse(tradeSessionStorage.isExchanging(character.id))
    }

    @Test
    fun shouldSendIncorrectTargetWhenTargetIsNotPlayerCharacter(): Unit = runBlocking {
        //Create character
        val character = createTestCharacter()
        val firstContext = sessionContextOf(character.id)!!

        //Create target
        val target = npcService.spawnAtPosition(
            template = NpcRegistry.register(FatDummyGremlin),
            spawnPosition = character.position.toSpawnPosition()
        )
        // when:
        withContext(firstContext) { tradeService.requestExchange(TradeRequest(target.id)) }

        // then:
        // Error is sent to initiator
        assertIs<SystemMessageResponse.IncorrectTarget>(firstContext.pullResponse())
        assertFalse(tradeSessionStorage.isExchanging(character.id))
    }

    @Test
    fun shouldSendIncorrectTargetWhenTargetIsPlayerHimself(): Unit = runBlocking {
        //Create character
        val character = createTestCharacter()
        val firstContext = sessionContextOf(character.id)!!

        // when:
        withContext(firstContext) { tradeService.requestExchange(TradeRequest(character.id)) }

        // then:
        // Error is sent to initiator
        assertIs<SystemMessageResponse.IncorrectTarget>(firstContext.pullResponse())
        assertFalse(tradeSessionStorage.isExchanging(character.id))
    }

    @Test
    fun shouldSendIsBusyWhenTargetIsAlreadyExchanging() = runBlocking {
        //Create first character
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        //Create second character
        val secondCharacter = createTestCharacter(name = "Pafnutius")
        val secondContext = sessionContextOf(secondCharacter.id)!!
        //Create third character
        val thirdCharacter = createTestCharacter(name = "Prochor")
        val thirdContext = sessionContextOf(thirdCharacter.id)!!

        // given:
        // first and second are exchanging
        tradeSessionStorage.save(TradeSession(firstCharacter, secondCharacter))

        // when:
        withContext(thirdContext) { tradeService.requestExchange(TradeRequest(firstCharacter.id)) }

        // then:
        // Error is sent to initiator
        assertIs<SystemMessageResponse.IsBusy>(thirdContext.pullResponse())

        // First and second are not disturbed :)
        delay(2.seconds)
        assertNull(firstContext.responseChannel.tryReceive().getOrNull())
        assertNull(secondContext.responseChannel.tryReceive().getOrNull())
    }

    @Test
    fun shouldSaveSessionAndNotifyWhenValid(): Unit = runBlocking {
        //Create first character
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        //Create second character
        val secondCharacter = createTestCharacter(name = "Pafnutius")
        val secondContext = sessionContextOf(secondCharacter.id)!!

        // when:
        withContext(firstContext) { tradeService.requestExchange(TradeRequest(secondCharacter.id)) }

        // then:
        // SystemMessage is sent to the initiator
        val systemMessage = assertIs<SystemMessageResponse.YouHaveRequestedTrade>(firstContext.pullResponse())
        assertEquals(secondCharacter.name, systemMessage.partnerName)

        // Trade request is sent to target
        val tradeRequest = assertIs<TradeRequestResponse>(secondContext.pullResponse())
        assertEquals(firstCharacter.id, tradeRequest.initiatorId)

        //Trade session is saved
        val firstTradeSession = assertNotNull(tradeSessionStorage.findByCharacterId(firstCharacter.id))
        val secondTradeSession = assertNotNull(tradeSessionStorage.findByCharacterId(secondCharacter.id))
        assertSame(firstTradeSession, secondTradeSession)
    }

    @Test
    fun shouldCancelTradeAndNotifyWhenNotApproved(): Unit = runBlocking {
        //Create first character
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        //Create second character
        val secondCharacter = createTestCharacter(name = "Pafnutius")
        val secondContext = sessionContextOf(secondCharacter.id)!!

        // given:
        // first and second are exchanging
        tradeSessionStorage.save(TradeSession(firstCharacter, secondCharacter))

        // when:
        withContext(secondContext) { tradeService.approveTrade(TradeApproveRequest(approved = false)) }

        // then:
        // Cancel response is sent to both initiator and target
        assertIs<TradeFinishedResponse>(firstContext.pullResponse())
        val systemMessageResponse = assertIs<SystemMessageResponse.CancelledTrade>(firstContext.pullResponse())
        assertEquals(secondCharacter.name, systemMessageResponse.partnerName)

        assertIs<TradeFinishedResponse>(secondContext.pullResponse())
        val systemMessageResponse2 = assertIs<SystemMessageResponse.CancelledTrade>(secondContext.pullResponse())
        assertEquals(secondCharacter.name, systemMessageResponse2.partnerName)

        //Trade session is removed
        assertNull(tradeSessionStorage.findByCharacterIdOrNull(firstCharacter.id))
        assertNull(tradeSessionStorage.findByCharacterIdOrNull(secondCharacter.id))
    }

    @Test
    fun shouldSendActionFailedWhenCharacterIsNotTrading(): Unit = runBlocking {
        //Create first character
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!

        // when:
        withContext(firstContext) { tradeService.approveTrade(TradeApproveRequest(approved = false)) }

        // then:
        assertIs<ActionFailedResponse>(firstContext.pullResponse())
    }

    @Test
    fun shouldBeginTradeAndNotifyBothWhenApproved(): Unit = runBlocking {
        //Create first character
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        val demonSplinter = createTestItem(DemonSplinter.id, firstCharacter)

        //Check that there are several items in character inventory
        assertEquals(6, firstCharacter.inventory.size)

        //Create second character
        val secondCharacter = createTestCharacter(name = "Pafnutius")
        val secondContext = sessionContextOf(secondCharacter.id)!!
        val heavensDivider = createTestItem(HeavensDivider.id, secondCharacter)

        //Check that there are several items in character inventory
        assertEquals(6, secondCharacter.inventory.size)

        tradeSessionStorage.save(TradeSession(firstCharacter, secondCharacter))

        withContext(secondContext) {
            tradeService.approveTrade(TradeApproveRequest(approved = true))
        }

        val initiatorMessage = assertIs<SystemMessageResponse.YouBeginTrading>(firstContext.pullResponse())
        assertEquals(secondCharacter.name, initiatorMessage.partnerName)
        val tradeStart1 = assertIs<TradeStartResponse>(firstContext.pullResponse())
        assertEquals(1, tradeStart1.itemsToExchange.size)
        assertEquals(demonSplinter.id, tradeStart1.itemsToExchange.firstOrNull()?.id)

        val targetMessage = assertIs<SystemMessageResponse.YouBeginTrading>(secondContext.pullResponse())
        assertEquals(firstCharacter.name, targetMessage.partnerName)
        val tradeStart2 = assertIs<TradeStartResponse>(secondContext.pullResponse())
        assertEquals(1, tradeStart2.itemsToExchange.size)
        assertEquals(heavensDivider.id, tradeStart2.itemsToExchange.firstOrNull()?.id)

        assertNotNull(tradeSessionStorage.findByCharacterId(firstCharacter.id))
        assertNotNull(tradeSessionStorage.findByCharacterId(secondCharacter.id))
    }

    @Test
    fun shouldSendActionFailedWhenInitiatorApprovesOwnTrade() = runBlocking {
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        val secondCharacter = createTestCharacter(name = "Pafnutius")
        val secondContext = sessionContextOf(secondCharacter.id)!!

        tradeSessionStorage.save(TradeSession(firstCharacter, secondCharacter))

        withContext(firstContext) {
            tradeService.approveTrade(TradeApproveRequest(approved = true))
        }

        assertIs<ActionFailedResponse>(firstContext.pullResponse())

        delay(2.seconds)
        assertNull(secondContext.responseChannel.tryReceive().getOrNull())
    }

    @Test
    fun shouldSendActionFailedWhenConfirmingWithoutSession(): Unit = runBlocking {
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        withContext(context) {
            tradeService.confirmTrade(TradeConfirmRequest(confirmed = true))
        }

        assertIs<ActionFailedResponse>(context.pullResponse())
    }

    @Test
    fun shouldCancelTradeAndNotifyBothWhenConfirmRejected() = runBlocking {
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        val secondCharacter = createTestCharacter(name = "Pafnutius")
        val secondContext = sessionContextOf(secondCharacter.id)!!

        tradeSessionStorage.save(TradeSession(firstCharacter, secondCharacter))

        withContext(secondContext) {
            tradeService.confirmTrade(TradeConfirmRequest(confirmed = false))
        }

        assertIs<TradeFinishedResponse>(firstContext.pullResponse())
        val firstCancelMessage = assertIs<SystemMessageResponse.CancelledTrade>(firstContext.pullResponse())
        assertEquals(secondCharacter.name, firstCancelMessage.partnerName)

        assertIs<TradeFinishedResponse>(secondContext.pullResponse())
        val secondCancelMessage = assertIs<SystemMessageResponse.CancelledTrade>(secondContext.pullResponse())
        assertEquals(secondCharacter.name, secondCancelMessage.partnerName)

        assertNull(tradeSessionStorage.findByCharacterIdOrNull(firstCharacter.id))
        assertNull(tradeSessionStorage.findByCharacterIdOrNull(secondCharacter.id))
    }

    @Test
    fun shouldNotifyPartnerAndBothWhenInitiatorConfirmsTrade(): Unit = runBlocking {
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        val secondCharacter = createTestCharacter(name = "Pafnutius")
        val secondContext = sessionContextOf(secondCharacter.id)!!

        tradeSessionStorage.save(TradeSession(firstCharacter, secondCharacter))

        withContext(firstContext) {
            tradeService.confirmTrade(TradeConfirmRequest(confirmed = true))
        }

        assertIs<SystemMessageResponse.ConfirmedTrade>(firstContext.pullResponse())

        assertIs<TradePartnerConfirmed>(secondContext.pullResponse())
        assertIs<SystemMessageResponse.ConfirmedTrade>(secondContext.pullResponse())
    }

    @Test
    fun shouldNotifyPartnerAndBothWhenTargetConfirmsTrade(): Unit = runBlocking {
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        val secondCharacter = createTestCharacter(name = "Pafnutius")
        val secondContext = sessionContextOf(secondCharacter.id)!!

        tradeSessionStorage.save(TradeSession(firstCharacter, secondCharacter))

        withContext(secondContext) {
            tradeService.confirmTrade(TradeConfirmRequest(confirmed = true))
        }

        assertIs<TradePartnerConfirmed>(firstContext.pullResponse())
        assertIs<SystemMessageResponse.ConfirmedTrade>(firstContext.pullResponse())

        assertIs<SystemMessageResponse.ConfirmedTrade>(secondContext.pullResponse())
    }

    @Test
    fun shouldCancelTradeAndNotifyBothWhenPublicCancelTradeCalled(): Unit = runBlocking {
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        val secondCharacter = createTestCharacter(name = "Pafnutius")
        val secondContext = sessionContextOf(secondCharacter.id)!!

        tradeSessionStorage.save(TradeSession(firstCharacter, secondCharacter))

        tradeService.cancelTradeIfTrading(secondCharacter)

        assertIs<TradeFinishedResponse>(firstContext.pullResponse())
        val firstCancelMessage = assertIs<SystemMessageResponse.CancelledTrade>(firstContext.pullResponse())
        assertEquals(secondCharacter.name, firstCancelMessage.partnerName)

        assertIs<TradeFinishedResponse>(secondContext.pullResponse())
        val secondCancelMessage = assertIs<SystemMessageResponse.CancelledTrade>(secondContext.pullResponse())
        assertEquals(secondCharacter.name, secondCancelMessage.partnerName)

        assertNull(tradeSessionStorage.findByCharacterIdOrNull(firstCharacter.id))
        assertNull(tradeSessionStorage.findByCharacterIdOrNull(secondCharacter.id))
    }

    @Test
    fun shouldDoNothingWhenCancelTradeCalledWithoutSession() = runBlocking {
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        tradeService.cancelTradeIfTrading(character)
        assertNull(context.responseChannel.tryReceive().getOrNull())
    }

    @Test
    fun shouldAddItemAndNotifyBothWhenValid() = runBlocking {
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        val demonSplinter = createTestItem(DemonSplinter.id, firstCharacter)

        val secondCharacter = createTestCharacter(name = "Pafnutius")
        val secondContext = sessionContextOf(secondCharacter.id)!!

        tradeSessionStorage.save(TradeSession(firstCharacter, secondCharacter))

        withContext(firstContext) {
            tradeService.addItem(TradeAddItemRequest(0, demonSplinter.id, 1))
        }

        val selfMessage = assertIs<TradeItemAdded.BySelf>(firstContext.pullResponse())
        assertEquals(demonSplinter.id, selfMessage.item.id)
        assertEquals(1, selfMessage.amount)

        val partnerMessage = assertIs<TradeItemAdded.ByPartner>(secondContext.pullResponse())
        assertEquals(demonSplinter.id, partnerMessage.item.id)
        assertEquals(1, partnerMessage.amount)
    }

    @Test
    fun shouldNotifyPartnerAndSelfWhenTargetAddsItem() = runBlocking {
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        val secondCharacter = createTestCharacter(name = "Pafnutius")
        val secondContext = sessionContextOf(secondCharacter.id)!!
        val heavensDivider = createTestItem(HeavensDivider.id, secondCharacter)

        tradeSessionStorage.save(TradeSession(firstCharacter, secondCharacter))

        withContext(secondContext) {
            tradeService.addItem(TradeAddItemRequest(0, heavensDivider.id, 1))
        }

        // Автор добавления получает BySelf
        val selfMessage = assertIs<TradeItemAdded.BySelf>(secondContext.pullResponse())
        assertEquals(heavensDivider.id, selfMessage.item.id)
        assertEquals(1, selfMessage.amount)

        // Партнёр получает ByPartner
        val partnerMessage = assertIs<TradeItemAdded.ByPartner>(firstContext.pullResponse())
        assertEquals(heavensDivider.id, partnerMessage.item.id)
        assertEquals(1, partnerMessage.amount)
    }

    @Test
    fun shouldSendNothingHappenedWhenItemNotFound(): Unit = runBlocking {
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        val secondCharacter = createTestCharacter(name = "Pafnutius")

        tradeSessionStorage.save(TradeSession(firstCharacter, secondCharacter))

        withContext(firstContext) {
            tradeService.addItem(TradeAddItemRequest(0, 999_999, 1))
        }

        assertIs<SystemMessageResponse.NothingHappened>(firstContext.pullResponse())
    }

    @Test
    fun shouldSendNothingHappenedWhenAmountExceedsOwned(): Unit = runBlocking {
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        val demonSplinter = createTestItem(DemonSplinter.id, firstCharacter)

        val secondCharacter = createTestCharacter(name = "Pafnutius")

        tradeSessionStorage.save(TradeSession(firstCharacter, secondCharacter))

        withContext(firstContext) {
            tradeService.addItem(TradeAddItemRequest(0, demonSplinter.id, demonSplinter.amount + 1))
        }

        assertIs<SystemMessageResponse.NothingHappened>(firstContext.pullResponse())
    }

    @Test
    fun shouldSendNothingHappenedWhenItemIsNotExchangeable(): Unit = runBlocking {
        val firstCharacter = createTestCharacter()
        val firstContext = sessionContextOf(firstCharacter.id)!!
        val secondCharacter = createTestCharacter(name = "Pafnutius")

        tradeSessionStorage.save(TradeSession(firstCharacter, secondCharacter))

        // Экипированные / не подлежащие обмену предметы стартового набора
        val nonExchangeableItem = firstCharacter.inventory.first { !it.canBeExchanged }

        withContext(firstContext) {
            tradeService.addItem(TradeAddItemRequest(0, nonExchangeableItem.id, 1))
        }

        assertIs<SystemMessageResponse.NothingHappened>(firstContext.pullResponse())
    }

    @Test
    fun shouldSendActionFailedWhenAddingItemWithoutSession(): Unit = runBlocking {
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!
        val demonSplinter = createTestItem(DemonSplinter.id, character)

        withContext(context) {
            tradeService.addItem(TradeAddItemRequest(0, demonSplinter.id, 1))
        }

        assertIs<ActionFailedResponse>(context.pullResponse())
    }
}
