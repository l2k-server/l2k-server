package org.l2kserver.game.service

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.l2kserver.game.AbstractTests
import org.l2kserver.game.data.npc.FatDummyGremlin
import org.l2kserver.game.extensions.pullResponse
import org.l2kserver.game.extensions.toSpawnPosition
import org.l2kserver.game.handler.dto.request.TradeApproveRequest
import org.l2kserver.game.handler.dto.request.TradeRequest
import org.l2kserver.game.handler.dto.response.ActionFailedResponse
import org.l2kserver.game.handler.dto.response.SystemMessageResponse
import org.l2kserver.game.handler.dto.response.TradeRequestResponse
import org.l2kserver.game.model.actor.npc.NpcRegistry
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
        withContext(firstContext) { tradeService.startExchanging(TradeRequest(thirdCharacter.id)) }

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
        withContext(context) { tradeService.startExchanging(TradeRequest(character.id + 1)) }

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
        withContext(firstContext) { tradeService.startExchanging(TradeRequest(target.id)) }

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
        withContext(firstContext) { tradeService.startExchanging(TradeRequest(character.id)) }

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
        withContext(thirdContext) { tradeService.startExchanging(TradeRequest(firstCharacter.id)) }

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
        withContext(firstContext) { tradeService.startExchanging(TradeRequest(secondCharacter.id)) }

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
        val systemMessageResponse = assertIs<SystemMessageResponse.CancelledTrade>(firstContext.pullResponse())
        val systemMessageResponse2 = assertIs<SystemMessageResponse.CancelledTrade>(secondContext.pullResponse())

        assertEquals(secondCharacter.name, systemMessageResponse.partnerName)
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
}
