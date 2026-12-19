package org.l2kserver.game.service

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.assertThrows
import org.l2kserver.game.AbstractTests
import org.l2kserver.game.data.item.arrow.BoneArrow
import org.l2kserver.game.data.item.arrow.WoodenArrow
import org.l2kserver.game.data.item.etc.Adena
import org.l2kserver.game.data.item.weapon.DemonSplinter
import org.l2kserver.game.data.item.weapon.HeavensDivider
import org.l2kserver.game.domain.ItemEntity
import org.l2kserver.game.extensions.pullResponse
import org.l2kserver.game.extensions.toItemInWishList
import org.l2kserver.game.handler.dto.request.PrivateStoreBuySetMessageRequest
import org.l2kserver.game.handler.dto.request.PrivateStoreBuyStartRequest
import org.l2kserver.game.handler.dto.request.PrivateStoreBuySellToRequest
import org.l2kserver.game.handler.dto.response.ActionFailedResponse
import org.l2kserver.game.handler.dto.response.ChangePostureResponse
import org.l2kserver.game.handler.dto.response.CharacterInfoResponse
import org.l2kserver.game.handler.dto.response.FullCharacterResponse
import org.l2kserver.game.handler.dto.response.ItemListForPrivateStoreBuyResponse
import org.l2kserver.game.handler.dto.response.PlaySoundResponse
import org.l2kserver.game.handler.dto.response.PrivateStoreBuySetMessageResponse
import org.l2kserver.game.handler.dto.response.ShowPrivateStoreBuyResponse
import org.l2kserver.game.handler.dto.response.Sound
import org.l2kserver.game.handler.dto.response.StatusAttribute
import org.l2kserver.game.handler.dto.response.SystemMessageResponse
import org.l2kserver.game.handler.dto.response.UpdateItemOperation
import org.l2kserver.game.handler.dto.response.UpdateItemsResponse
import org.l2kserver.game.handler.dto.response.UpdateStatusResponse
import org.l2kserver.game.handler.dto.response.item
import org.l2kserver.game.handler.dto.response.operation
import org.l2kserver.game.model.actor.character.Posture
import org.l2kserver.game.model.actor.position.Position
import org.l2kserver.game.model.item.RequestedToBuyItem
import org.l2kserver.game.model.item.RequestedToSellToPrivateStoreItem
import org.l2kserver.game.model.trade.PrivateStore
import org.l2kserver.game.network.session.sessionContextOf
import org.springframework.beans.factory.annotation.Autowired
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("LargeClass")
class PrivateStoreServicePrivateStoreBuyTests(
    @param:Autowired private val privateStoreService: PrivateStoreService
): AbstractTests() {

    @Test
    fun shouldSendCharactersItemsForPrivateStoreBuy(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        //Create our goods
        val adena = createTestItem(Adena.id, character, 1000)
        val demonSplinter = createTestItem(DemonSplinter.id, character)
        val heavensDivider = createTestItem(HeavensDivider.id, character)

        withContext(context) { privateStoreService.getItemsForPrivateStoreBuy() }

        val response = assertIs<ItemListForPrivateStoreBuyResponse>(context.pullResponse())

        assertEquals(adena.amount, response.characterAdena)
        assertContains(response.itemsInInventory.map { it.itemId }, demonSplinter.id)
        assertContains(response.itemsInInventory.map { it.itemId }, heavensDivider.id)
        assertFalse(response.itemsInInventory.map { it.itemId }.contains(adena.id))
    }

    @Test
    fun shouldSuccessfullyStartPrivateStoreBuy(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        //Create customer
        val customerCharacter = createTestCharacter(name = "MrCustomer")
        val customerContext = sessionContextOf(customerCharacter.id)!!

        val testStoreMessage = "Baium Express"

        //Create items
        val arrowsAmount = 1000
        val arrowPrice = 2
        val woodenArrow = createTestItem(WoodenArrow.id, customerCharacter, arrowsAmount)

        val testWeaponsPrice = 50_000_000
        val demonSplinter = createTestItem(DemonSplinter.id, customerCharacter)
        val heavensDivider = createTestItem(HeavensDivider.id, customerCharacter)

        //Create adena
        createTestItem(Adena.id, character, testWeaponsPrice * 2 + arrowPrice * arrowsAmount)

        //Open our little store!
        withContext(context) {
            privateStoreService.setPrivateStoreBuyMessage(PrivateStoreBuySetMessageRequest(testStoreMessage))
            privateStoreService.startPrivateStoreBuy(PrivateStoreBuyStartRequest(
                items = listOf(
                    RequestedToBuyItem(woodenArrow.templateId, 0, arrowsAmount, arrowPrice),
                    RequestedToBuyItem(demonSplinter.templateId, 0, 1, testWeaponsPrice),
                    RequestedToBuyItem(heavensDivider.templateId, 0, 1, testWeaponsPrice)
                )
            ))
        }

        //Check our responses

        //First setMessageResponse is needed to it in private store interface
        val setStoreMessageResponse = assertIs<PrivateStoreBuySetMessageResponse>(context.pullResponse())
        assertEquals(testStoreMessage, setStoreMessageResponse.message)

        val changePostureResponse = assertIs<ChangePostureResponse>(context.pullResponse())
        assertEquals(Posture.SITTING, changePostureResponse.posture)

        val characterResponse = assertIs<FullCharacterResponse>(context.pullResponse())
        assertNotNull(characterResponse.character.privateStore)

        val store = assertIs<PrivateStore.Buy>(characterResponse.character.privateStore!!)
        assertEquals(testStoreMessage, store.title)

        val wishedHeavensDivider = store.items.find { it.templateId == heavensDivider.templateId }
        assertNotNull(wishedHeavensDivider, "No Heavens Divider found in private store (buy)!")
        assertEquals(1, wishedHeavensDivider.amount)
        assertEquals(testWeaponsPrice, wishedHeavensDivider.price)

        val wishedDemonSplinter = store.items.find { it.templateId == heavensDivider.templateId }
        assertNotNull(wishedDemonSplinter)
        assertEquals(1, wishedDemonSplinter.amount)
        assertEquals(testWeaponsPrice, wishedDemonSplinter.price)

        val wishedWoodenArrows = store.items.find { it.templateId == woodenArrow.templateId }
        assertNotNull(wishedWoodenArrows)
        assertEquals(arrowsAmount, wishedWoodenArrows.amount)
        assertEquals(arrowPrice, wishedWoodenArrows.price)

        val storeMessageResponse = assertIs<PrivateStoreBuySetMessageResponse>(context.pullResponse())
        assertEquals(testStoreMessage, storeMessageResponse.message)

        //Check customer responses
        val changePostureResponseForCustomer =
            assertIs<ChangePostureResponse>(customerContext.pullResponse())
        assertEquals(Posture.SITTING, changePostureResponseForCustomer.posture)

        val characterResponseForCustomer = assertIs<CharacterInfoResponse>(customerContext.pullResponse())
        assertNotNull(characterResponseForCustomer.character.privateStore)
        assertIs<PrivateStore.Buy>(characterResponse.character.privateStore!!)

        val storeMessageResponseForCustomer =
            assertIs<PrivateStoreBuySetMessageResponse>(customerContext.pullResponse())
        assertEquals(testStoreMessage, storeMessageResponseForCustomer.message)
    }

    @Test
    fun shouldFailToStartPrivateStoreBuyCauseOfNotEnoughAdena(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        val testStoreMessage = "Baium Express"

        //Create our goods

        //Open our little store!
        withContext(context) {
            privateStoreService.setPrivateStoreBuyMessage(PrivateStoreBuySetMessageRequest(testStoreMessage))
            privateStoreService.startPrivateStoreBuy(PrivateStoreBuyStartRequest(
                items = listOf(
                    RequestedToBuyItem(WoodenArrow.id, 0, 1000, 1),
                    RequestedToBuyItem(DemonSplinter.id, 0, 1, 50_000_000),
                    RequestedToBuyItem(HeavensDivider.id, 0, 1, 50_000_000)
                )
            ))
        }

        //Check our responses
        val setStoreMessageResponse = assertIs<PrivateStoreBuySetMessageResponse>(context.pullResponse())
        assertEquals(testStoreMessage, setStoreMessageResponse.message)

        assertIs<SystemMessageResponse.NotEnoughAdena>(context.pullResponse())
    }

    @Test
    fun shouldFailToStartPrivateStoreBuyCauseOfNonSellableItems(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        val testStoreMessage = "Baium Express"

        createTestItem(Adena.id, character, 50_000)

        //Open our little store!
        val exception = assertThrows<IllegalArgumentException> {
            withContext(context) {
                privateStoreService.setPrivateStoreBuyMessage(PrivateStoreBuySetMessageRequest(testStoreMessage))
                privateStoreService.startPrivateStoreBuy(PrivateStoreBuyStartRequest(
                    items = listOf(RequestedToBuyItem(Adena.id, 0, 1000, 1))
                ))
            }
        }

        assertContains(exception.message!!, "is trying to buy non-sellable item in private store (buy)")
    }

    @Test
    fun shouldOpenCurrentStoreBuySettingsWindowIfStoreAlreadyExists(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        //Create our goods
        val arrowsToBuyAmount = 1000
        val arrowsInInventoryAmount = 700
        val arrowPrice = 2
        val woodenArrow = createTestItem(
            WoodenArrow.id, character, arrowsInInventoryAmount
        )

        character.posture = Posture.SITTING
        character.privateStore = PrivateStore.Buy(
            title = "Wooden arrows - cheap and cheerful",
            items = listOf(woodenArrow.toItemInWishList(arrowPrice, arrowsToBuyAmount)),
        )

        //Get items for private store
        withContext(context) { privateStoreService.getItemsForPrivateStoreBuy() }

        //Check responses
        val standUpResponse = assertIs<ChangePostureResponse>(context.pullResponse())
        assertEquals(Posture.STANDING, standUpResponse.posture)
        assertIs<FullCharacterResponse>(context.pullResponse())

        val itemsForPrivateStoreBuyResponse = assertIs<ItemListForPrivateStoreBuyResponse>(
            context.pullResponse())

        assertEquals(1, itemsForPrivateStoreBuyResponse.itemsInInventory.size)
        val woodenArrowInInventory = assertNotNull(
            itemsForPrivateStoreBuyResponse.itemsInInventory.find { it.itemId == woodenArrow.id }
        )
        assertEquals(arrowsInInventoryAmount, woodenArrowInInventory.amount)

        assertEquals(1, itemsForPrivateStoreBuyResponse.itemsInStore.size)
        val woodenArrowToBuy = assertNotNull(
            itemsForPrivateStoreBuyResponse.itemsInStore.find { it.templateId == woodenArrow.templateId }
        )
        assertEquals(arrowsToBuyAmount, woodenArrowToBuy.amount)
    }

    @Test
    fun shouldOpenOtherCharactersPrivateStoreBuy(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        //Create customer
        val customerCharacter = createTestCharacter(name = "Customer")
        val customerContext = sessionContextOf(customerCharacter.id)!!

        //Create goods
        val woodenArrowsToBuyAmount = 1000
        val woodenArrowsInInventoryAmount = 700
        val woodenArrowPrice = 2

        val woodenArrow = createTestItem(WoodenArrow.id, customerCharacter, woodenArrowsInInventoryAmount)

        val boneArrowsToBuyAmount = 1000
        val boneArrowsInInventoryAmount = 1500
        val boneArrowPrice = 3

        val boneArrow = createTestItem(BoneArrow.id, customerCharacter, boneArrowsInInventoryAmount)

        character.posture = Posture.SITTING
        character.privateStore = PrivateStore.Buy(
            title = "Arrows - cheap and cheerful!",
            items = listOf(
                woodenArrow.toItemInWishList(woodenArrowPrice, woodenArrowsToBuyAmount),
                boneArrow.toItemInWishList(boneArrowPrice, boneArrowsToBuyAmount)
            )
        )

        //Get items for private store
        withContext(context) { withContext(customerContext) { privateStoreService.showPrivateStoreOf(character) }}

        //Check responses
        val response = assertIs<ShowPrivateStoreBuyResponse>(customerContext.pullResponse())
        assertEquals(character.id, response.ownerId)

        val privateStoreItems = (character.privateStore as? PrivateStore.Buy)?.items?.map { it.templateId }
        assertEquals(privateStoreItems, response.items.map { it.templateId })

        val woodenArrowsInResponse = response.items.find { it.templateId == WoodenArrow.id }
        assertNotNull(woodenArrowsInResponse)
        assertEquals(woodenArrowsInInventoryAmount, woodenArrowsInResponse.amount)

        val boneArrowsInResponse = response.items.find { it.templateId == BoneArrow.id }
        assertNotNull(boneArrowsInResponse)
        assertEquals(boneArrowsToBuyAmount, boneArrowsInResponse.amount)
    }

    @Test
    @Suppress("LongMethod")
    fun shouldSuccessfullySellItemsToPrivateStore(): Unit = runBlocking {
        // Create store owner
        val storeOwner = createTestCharacter(name = "StoreOwner")
        val storeOwnerContext = sessionContextOf(storeOwner.id)!!
        val storeOwnerAdenaAmount = 1000000
        createTestItem(Adena.id, storeOwner, storeOwnerAdenaAmount)

        // Create seller
        val seller = createTestCharacter(name = "Seller")
        val sellerContext = sessionContextOf(seller.id)!!

        // Create items for sale
        val arrowsAmount = 1000
        val arrowPrice = 2
        val demonSplinterPrice = 50_000
        val woodenArrow = createTestItem(WoodenArrow.id, seller, arrowsAmount)
        val demonSplinter = createTestItem(DemonSplinter.id, seller)

        // Create store
        storeOwner.privateStore = PrivateStore.Buy(
            title = "Sell tour items here",
            items = listOf(
                woodenArrow.toItemInWishList(arrowPrice, arrowsAmount),
                demonSplinter.toItemInWishList(demonSplinterPrice)
            )
        )
        storeOwner.posture = Posture.SITTING

        val arrowsToSellAmount = 500
        val totalPrice = arrowsToSellAmount * arrowPrice + demonSplinterPrice
        // Sell items!
        withContext(sellerContext) {
            privateStoreService.sellToPrivateStore(PrivateStoreBuySellToRequest(
                storeOwnerId = storeOwner.id,
                items = listOf(
                    RequestedToSellToPrivateStoreItem(
                        woodenArrow.id,
                        woodenArrow.templateId,
                        0,
                        arrowsToSellAmount,
                        arrowPrice
                    ),
                    RequestedToSellToPrivateStoreItem(
                        demonSplinter.id,
                        demonSplinter.templateId,
                        0,
                        1,
                        demonSplinterPrice
                    )
                )
            ))
        }

        // Check sellers packets

        //System messages
        val soldArrowsSystemMessage = assertIs<SystemMessageResponse.OtherHasPurchasedStackable>(
            sellerContext.pullResponse()
        )
        assertEquals(storeOwner.name, soldArrowsSystemMessage.customerName)
        assertEquals(500, soldArrowsSystemMessage.amount)
        assertEquals(WoodenArrow.id, soldArrowsSystemMessage.item.templateId)

        val soldDemonSplinterSystemMessage = assertIs<SystemMessageResponse.OtherHasPurchasedNonStackable>(
            sellerContext.pullResponse()
        )
        assertEquals(storeOwner.name, soldDemonSplinterSystemMessage.customerName)
        assertEquals(DemonSplinter.id, soldDemonSplinterSystemMessage.item.templateId)

        // UpdateItems response of seller
        val sellerUpdateItems = assertIs<UpdateItemsResponse>(sellerContext.pullResponse())
        assertEquals(3, sellerUpdateItems.operations.size)

        val sellerAdenaOperation = sellerUpdateItems.operations.find { it.item.templateId == Adena.id }
        assertNotNull(sellerAdenaOperation)
        assertEquals(UpdateItemOperation.ADD, sellerAdenaOperation.operation)
        assertEquals(totalPrice, sellerAdenaOperation.item.amount)

        val sellerArrowOperation = sellerUpdateItems.operations.find { it.item.templateId == WoodenArrow.id }
        assertNotNull(sellerArrowOperation)
        assertEquals(UpdateItemOperation.MODIFY, sellerArrowOperation.operation)
        assertEquals(arrowsAmount - arrowsToSellAmount, sellerArrowOperation.item.amount)

        val sellerSplinterOperation = sellerUpdateItems.operations.find { it.item.templateId == DemonSplinter.id }
        assertNotNull(sellerSplinterOperation)
        assertEquals(UpdateItemOperation.REMOVE, sellerSplinterOperation.operation)

        // Update cur load of seller
        val sellerUpdateStatus = assertIs<UpdateStatusResponse>(sellerContext.pullResponse())
        assertEquals(StatusAttribute.CUR_LOAD, sellerUpdateStatus.attributes.keys.first())

        // Check store owner packets
        val boughtArrowsSystemMessage = assertIs<SystemMessageResponse.YouHavePurchasedStackable>(
            storeOwnerContext.pullResponse()
        )
        assertEquals(seller.name, boughtArrowsSystemMessage.sellerName)
        assertEquals(arrowsToSellAmount, boughtArrowsSystemMessage.amount)
        assertEquals(WoodenArrow.id, boughtArrowsSystemMessage.item.templateId)

        val storeOwnerSystemMessage = assertIs<SystemMessageResponse.YouHavePurchasedNonStackable>(
            storeOwnerContext.pullResponse()
        )
        assertEquals(seller.name, storeOwnerSystemMessage.sellerName)
        assertEquals(DemonSplinter.id, storeOwnerSystemMessage.item.templateId)

        // UpdateItems response of seller
        val storeOwnerUpdateItems = assertIs<UpdateItemsResponse>(storeOwnerContext.pullResponse())
        assertEquals(3, storeOwnerUpdateItems.operations.size)

        val storeOwnerAdenaOperation = storeOwnerUpdateItems.operations.find { it.item.templateId == Adena.id }
        assertNotNull(storeOwnerAdenaOperation)
        assertEquals(UpdateItemOperation.MODIFY, storeOwnerAdenaOperation.operation)
        assertEquals(storeOwnerAdenaAmount - totalPrice, storeOwnerAdenaOperation.item.amount)

        val storeOwnerArrowOperation = storeOwnerUpdateItems.operations.find { it.item.templateId == WoodenArrow.id }
        assertNotNull(storeOwnerArrowOperation)
        assertEquals(UpdateItemOperation.ADD, storeOwnerArrowOperation.operation)
        assertEquals(arrowsToSellAmount, storeOwnerArrowOperation.item.amount)

        val storeOwnerSplinterOperation = storeOwnerUpdateItems.operations.find {
            it.item.templateId == DemonSplinter.id
        }
        assertNotNull(storeOwnerSplinterOperation)
        assertEquals(UpdateItemOperation.ADD, storeOwnerSplinterOperation.operation)
        assertEquals(1, storeOwnerSplinterOperation.item.amount)

        val storeOwnerUpdateStatus = assertIs<UpdateStatusResponse>(storeOwnerContext.pullResponse())
        assertEquals(StatusAttribute.CUR_LOAD, storeOwnerUpdateStatus.attributes.keys.first())

        transaction {
            // Check adena in database
            val storeOwnerAdenaInDb = ItemEntity
                .findAllByOwnerIdAndTemplateId(storeOwner.id, Adena.id).firstOrNull()
            assertNotNull(storeOwnerAdenaInDb)
            assertEquals(storeOwnerAdenaAmount - totalPrice, storeOwnerAdenaInDb.amount)

            val sellerAdenaInDb = ItemEntity
                .findAllByOwnerIdAndTemplateId(seller.id, Adena.id).firstOrNull()
            assertNotNull(sellerAdenaInDb)
            assertEquals(totalPrice, sellerAdenaInDb.amount)

            // Check items in database
            val storeOwnerArrow = ItemEntity
                .findAllByOwnerIdAndTemplateId(storeOwner.id, WoodenArrow.id).firstOrNull()
            assertNotNull(storeOwnerArrow)
            assertEquals(arrowsToSellAmount, storeOwnerArrow.amount)

            val sellerArrow = ItemEntity
                .findAllByOwnerIdAndTemplateId(seller.id, WoodenArrow.id).firstOrNull()
            assertNotNull(sellerArrow)
            assertEquals(arrowsAmount - arrowsToSellAmount, sellerArrow.amount)

            val storeOwnerSplinter = ItemEntity
                .findAllByOwnerIdAndTemplateId(storeOwner.id, DemonSplinter.id).firstOrNull()
            assertNotNull(storeOwnerSplinter)
            assertEquals(1, storeOwnerSplinter.amount)

            val sellerSplinter = ItemEntity
                .findAllByOwnerIdAndTemplateId(seller.id, DemonSplinter.id).firstOrNull()
            assertNull(sellerSplinter)
        }
    }

    @Test
    fun shouldFailToSellWhenStoreOwnerNotEnoughAdena(): Unit = runBlocking {
        // Create store owner and customer
        val storeOwner = createTestCharacter(name = "StoreOwner")
        val storeOwnerAdenaAmountBefore = 500
        createTestItem(Adena.id, storeOwner, storeOwnerAdenaAmountBefore)

        val seller = createTestCharacter(name = "Seller")
        val sellerContext = sessionContextOf(seller.id)!!

        // Create item to sell
        val woodenArrow = createTestItem(WoodenArrow.id, seller, 1000)
        val arrowPrice = storeOwnerAdenaAmountBefore * 2

        // Create store
        storeOwner.privateStore = PrivateStore.Buy(
            title = "Sell tour items here",
            items = listOf(woodenArrow.toItemInWishList(arrowPrice))
        )
        storeOwner.posture = Posture.SITTING

        // Try to sell!
        withContext(sellerContext) {
            privateStoreService.sellToPrivateStore(PrivateStoreBuySellToRequest(
                storeOwnerId = storeOwner.id,
                items = listOf(
                    RequestedToSellToPrivateStoreItem(
                        woodenArrow.id,
                        woodenArrow.templateId,
                        0,
                        1,
                        arrowPrice
                    ))
            ))
        }

        // Check action failed response
        assertIs<ActionFailedResponse>(sellerContext.pullResponse())

        // Verify that transaction did not occur by checking database state
        transaction {
            val storeOwnerAdenaAmountAfter = ItemEntity
                .findAllByOwnerIdAndTemplateId(storeOwner.id, Adena.id).firstOrNull()?.amount ?: 0
            assertEquals(
                storeOwnerAdenaAmountBefore,
                storeOwnerAdenaAmountAfter,
                "Store owner's adena should remain unchanged"
            )

            val sellerAdena = ItemEntity
                .findAllByOwnerIdAndTemplateId(seller.id, Adena.id).firstOrNull()
            assertNull(sellerAdena, "Seller should not have received any adena")

            val storeOwnerArrow = ItemEntity
                .findAllByOwnerIdAndTemplateId(storeOwner.id, WoodenArrow.id).firstOrNull()
            assertNull(storeOwnerArrow, "Store owner should not have received any arrows")

            val sellerArrow = ItemEntity
                .findAllByOwnerIdAndTemplateId(seller.id, WoodenArrow.id).firstOrNull()
            assertNotNull(sellerArrow)
            assertEquals(1000, sellerArrow.amount, "Seller's arrows should remain unchanged")
        }
    }

    @Test
    fun shouldFailToSellWhenItemsNotInInventory(): Unit = runBlocking {
        // Create store owner and customer
        val storeOwner = createTestCharacter(name = "StoreOwner")
        val storeOwnerAdenaAmountBefore = 1_000_000
        createTestItem(Adena.id, storeOwner, storeOwnerAdenaAmountBefore)

        val seller = createTestCharacter(name = "Seller")
        val sellerContext = sessionContextOf(seller.id)!!

        // Create item to sell
        val woodenArrowAmount = 1000
        val woodenArrow = createTestItem(WoodenArrow.id, seller, woodenArrowAmount)
        val arrowPrice = 2

        // Create store
        storeOwner.privateStore = PrivateStore.Buy(
            title = "Sell tour items here",
            items = listOf(woodenArrow.toItemInWishList(arrowPrice))
        )
        storeOwner.posture = Posture.SITTING

        // Try to sell more than we have
        withContext(sellerContext) {
            privateStoreService.sellToPrivateStore(PrivateStoreBuySellToRequest(
                storeOwnerId = storeOwner.id,
                items = listOf(
                    RequestedToSellToPrivateStoreItem(
                        woodenArrow.id,
                        woodenArrow.templateId,
                        0,
                        woodenArrowAmount * 2,
                        arrowPrice
                    )
                )
            ))
        }

        // Check action failed
        assertIs<ActionFailedResponse>(sellerContext.pullResponse())

        transaction {
            // Check items in database
            val storeOwnerAdena = ItemEntity.findAllByOwnerIdAndTemplateId(storeOwner.id, Adena.id).firstOrNull()
            assertNotNull(storeOwnerAdena)
            assertEquals(storeOwnerAdenaAmountBefore, storeOwnerAdena.amount)

            val sellerArrow = ItemEntity.findAllByOwnerIdAndTemplateId(seller.id, WoodenArrow.id).firstOrNull()
            assertNotNull(sellerArrow)
            assertEquals(woodenArrowAmount, sellerArrow.amount)

            val storeOwnerArrow = ItemEntity.findAllByOwnerIdAndTemplateId(storeOwner.id, WoodenArrow.id).firstOrNull()
            assertNull(storeOwnerArrow)
        }
    }

    @Test
    fun shouldFailToSellWhenStoreClosed(): Unit = runBlocking {
        // Create store owner and customer
        val storeOwner = createTestCharacter(name = "StoreOwner")
        val storeOwnerAdenaAmountBefore = 1_000_000
        createTestItem(Adena.id, storeOwner, storeOwnerAdenaAmountBefore)

        val seller = createTestCharacter(name = "Seller")
        val sellerContext = sessionContextOf(seller.id)!!
        val woodenArrowAmount = 1000
        val woodenArrow = createTestItem(WoodenArrow.id, seller, woodenArrowAmount)

        // Try to sell to non-existent store
        withContext(sellerContext) {
            privateStoreService.sellToPrivateStore(PrivateStoreBuySellToRequest(
                storeOwnerId = storeOwner.id,
                items = listOf(RequestedToSellToPrivateStoreItem(woodenArrow.id, woodenArrow.templateId, 0, 1, 2))
            ))
        }

        // Check action failed
        assertIs<ActionFailedResponse>(sellerContext.pullResponse())

        transaction {
            // Check items in database
            val storeOwnerAdena = ItemEntity.findAllByOwnerIdAndTemplateId(storeOwner.id, Adena.id).firstOrNull()
            assertNotNull(storeOwnerAdena)
            assertEquals(storeOwnerAdenaAmountBefore, storeOwnerAdena.amount)

            val sellerArrow = ItemEntity.findAllByOwnerIdAndTemplateId(seller.id, WoodenArrow.id).firstOrNull()
            assertNotNull(sellerArrow)
            assertEquals(woodenArrowAmount, sellerArrow.amount)

            val storeOwnerArrow = ItemEntity.findAllByOwnerIdAndTemplateId(storeOwner.id, WoodenArrow.id).firstOrNull()
            assertNull(storeOwnerArrow)
        }
    }

    @Test
    fun shouldFailToSellWhenTooFar(): Unit = runBlocking {
        // Create store owner and customer
        val storeOwner = createTestCharacter(name = "StoreOwner")
        val storeOwnerAdenaAmountBefore = 1_000_000
        createTestItem(Adena.id, storeOwner, storeOwnerAdenaAmountBefore)

        val seller = createTestCharacter(name = "Seller")
        val sellerContext = sessionContextOf(seller.id)!!
        val arrowPrice = 2
        val woodenArrowAmount = 1000
        val woodenArrow = createTestItem(WoodenArrow.id, seller, woodenArrowAmount)

        // Create store
        storeOwner.privateStore = PrivateStore.Buy(
            title = "Sell tour items here",
            items = listOf(woodenArrow.toItemInWishList(arrowPrice))
        )
        storeOwner.posture = Posture.SITTING

        // Teleport seller to far, far away
        transaction { seller.position = Position(1000, 1000, 0) }

        // Try to sell
        withContext(sellerContext) {
            privateStoreService.sellToPrivateStore(PrivateStoreBuySellToRequest(
                storeOwnerId = storeOwner.id,
                items = listOf(RequestedToSellToPrivateStoreItem(woodenArrow.id, woodenArrow.templateId, 0, 1, 2))
            ))
        }

        // Check packets
        val soundResponse = assertIs<PlaySoundResponse>(sellerContext.pullResponse())
        assertEquals(Sound.ITEMSOUND_SYS_SHORTAGE, soundResponse.sound)
        
        assertIs<ActionFailedResponse>(sellerContext.pullResponse())

        transaction {
            // Check items in database
            val storeOwnerAdena = ItemEntity
                .findAllByOwnerIdAndTemplateId(storeOwner.id, Adena.id).firstOrNull()
            assertNotNull(storeOwnerAdena)
            assertEquals(storeOwnerAdenaAmountBefore, storeOwnerAdena.amount)

            val sellerArrow = ItemEntity
                .findAllByOwnerIdAndTemplateId(seller.id, WoodenArrow.id).firstOrNull()
            assertNotNull(sellerArrow)
            assertEquals(woodenArrowAmount, sellerArrow.amount)

            val storeOwnerArrow = ItemEntity
                .findAllByOwnerIdAndTemplateId(storeOwner.id, WoodenArrow.id).firstOrNull()
            assertNull(storeOwnerArrow)
        }
    }

}
