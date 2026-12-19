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
import org.l2kserver.game.data.item.weapon.TallumBladeDarkLegionsEdge
import org.l2kserver.game.domain.ItemEntity
import org.l2kserver.game.extensions.pullResponse
import org.l2kserver.game.extensions.toItemOnSale
import org.l2kserver.game.handler.dto.request.PrivateStoreSellBuyInRequest
import org.l2kserver.game.handler.dto.request.PrivateStoreSellSetMessageRequest
import org.l2kserver.game.handler.dto.request.PrivateStoreSellStartRequest
import org.l2kserver.game.handler.dto.response.ActionFailedResponse
import org.l2kserver.game.handler.dto.response.ChangePostureResponse
import org.l2kserver.game.handler.dto.response.CharacterInfoResponse
import org.l2kserver.game.handler.dto.response.FullCharacterResponse
import org.l2kserver.game.handler.dto.response.ItemListForPrivateStoreSellResponse
import org.l2kserver.game.handler.dto.response.PrivateStoreSellSetMessageResponse
import org.l2kserver.game.handler.dto.response.ShowPrivateStoreSellResponse
import org.l2kserver.game.handler.dto.response.StatusAttribute
import org.l2kserver.game.handler.dto.response.SystemMessageResponse
import org.l2kserver.game.handler.dto.response.UpdateItemOperation
import org.l2kserver.game.handler.dto.response.UpdateItemsResponse
import org.l2kserver.game.handler.dto.response.UpdateStatusResponse
import org.l2kserver.game.handler.dto.response.item
import org.l2kserver.game.handler.dto.response.operation
import org.l2kserver.game.model.actor.character.Posture
import org.l2kserver.game.model.item.RequestedToSellItem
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
import kotlin.test.assertTrue

@Suppress("LargeClass")
class PrivateStoreServicePrivateStoreSellTests(
    @param:Autowired private val privateStoreService: PrivateStoreService
): AbstractTests() {

    @Test
    fun shouldSendCharactersSellableItems(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        //Create our goods
        val adena = createTestItem(Adena.id, character, 1000)
        val demonSplinter = createTestItem(DemonSplinter.id, character)
        val heavensDivider = createTestItem(HeavensDivider.id, character)

        withContext(context) { privateStoreService.getItemsForPrivateStoreSell() }

        val response = assertIs<ItemListForPrivateStoreSellResponse>(context.pullResponse())

        assertFalse(response.packageSale)
        assertEquals(adena.amount, response.characterAdena)
        assertContains(response.itemsInInventory.map { it.itemId }, demonSplinter.id)
        assertContains(response.itemsInInventory.map { it.itemId }, heavensDivider.id)
        assertFalse(response.itemsInInventory.map { it.itemId }.contains(adena.id))
    }

    @Test
    fun shouldStartPrivateStoreSell(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        //Create customer
        val customerCharacter = createTestCharacter(name = "MrCustomer")
        val customerContext = sessionContextOf(customerCharacter.id)!!

        val testStoreMessage = "Baium Express"

        //Create our goods
        val arrowsAmount = 1000
        val arrowPrice = 2
        val woodenArrow = createTestItem(WoodenArrow.id, character, arrowsAmount)

        val testWeaponsPrice = 50_000_000
        val demonSplinter = createTestItem(DemonSplinter.id, character)
        val heavensDivider = createTestItem(HeavensDivider.id, character)

        //Open our little store!
        withContext(context) {
            privateStoreService.setPrivateStoreSellMessage(PrivateStoreSellSetMessageRequest(testStoreMessage))
            privateStoreService.startPrivateStoreSell(PrivateStoreSellStartRequest(
                packageSale = false,
                items = listOf(
                    RequestedToSellItem(woodenArrow.id, arrowsAmount, arrowPrice),
                    RequestedToSellItem(demonSplinter.id, 1, testWeaponsPrice),
                    RequestedToSellItem(heavensDivider.id, 1, testWeaponsPrice)
                )
            ))
        }

        //Check our responses
        val setStoreMessageResponse = assertIs<PrivateStoreSellSetMessageResponse>(context.pullResponse())
        assertEquals(testStoreMessage, setStoreMessageResponse.message)

        val changePostureResponse = assertIs<ChangePostureResponse>(context.pullResponse())
        assertEquals(Posture.SITTING, changePostureResponse.posture)

        val characterResponse = assertIs<FullCharacterResponse>(context.pullResponse())
        assertNotNull(characterResponse.character.privateStore)

        val store = assertIs<PrivateStore.Sell>(characterResponse.character.privateStore!!)
        assertEquals(testStoreMessage, store.title)

        assertNotNull(store.items[heavensDivider.id])
        assertEquals(1, store.items[heavensDivider.id]!!.amount)
        assertEquals(testWeaponsPrice, store.items[heavensDivider.id]!!.price)

        assertNotNull(store.items[demonSplinter.id])
        assertEquals(1, store.items[demonSplinter.id]!!.amount)
        assertEquals(testWeaponsPrice, store.items[demonSplinter.id]!!.price)

        assertNotNull(store.items[woodenArrow.id])
        assertEquals(arrowsAmount, store.items[woodenArrow.id]!!.amount)
        assertEquals(arrowPrice, store.items[woodenArrow.id]!!.price)

        val storeMessageResponse = assertIs<PrivateStoreSellSetMessageResponse>(context.pullResponse())
        assertEquals(testStoreMessage, storeMessageResponse.message)

        //Check customer responses
        val changePostureResponseForCustomer =
            assertIs<ChangePostureResponse>(customerContext.pullResponse())
        assertEquals(Posture.SITTING, changePostureResponseForCustomer.posture)

        val characterResponseForCustomer = assertIs<CharacterInfoResponse>(customerContext.pullResponse())
        assertNotNull(characterResponseForCustomer.character.privateStore)
        assertIs<PrivateStore.Sell>(characterResponse.character.privateStore!!)

        val storeMessageResponseForCustomer =
            assertIs<PrivateStoreSellSetMessageResponse>(customerContext.pullResponse())
        assertEquals(testStoreMessage, storeMessageResponseForCustomer.message)
    }

    @Test
    fun shouldOpenCurrentStoreSettingsWindowIfStoreAlreadyExists(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        //Create our goods
        val arrowsForSaleAmount = 300
        val arrowsInInventoryAmount = 700
        val arrowPrice = 2
        val woodenArrow = createTestItem(
            WoodenArrow.id, character, arrowsForSaleAmount+arrowsInInventoryAmount
        )

        character.posture = Posture.SITTING
        character.privateStore = PrivateStore.Sell(
            title = "Wooden arrows - cheap and cheerful",
            items = listOf(woodenArrow.toItemOnSale(arrowPrice, arrowsForSaleAmount)),
            packageSale = true
        )

        //Get items for private store
        withContext(context) { privateStoreService.getItemsForPrivateStoreSell() }

        //Check responses
        val standUpResponse = assertIs<ChangePostureResponse>(context.pullResponse())
        assertEquals(Posture.STANDING, standUpResponse.posture)
        assertIs<FullCharacterResponse>(context.pullResponse())

        val itemsForPrivateStoreSellResponse = assertIs<ItemListForPrivateStoreSellResponse>(
            context.pullResponse()
        )

        assertTrue(itemsForPrivateStoreSellResponse.packageSale, "packageSale must be 'true'")

        assertEquals(1, itemsForPrivateStoreSellResponse.itemsInInventory.size)
        val woodenArrowInInventory = assertNotNull(
            itemsForPrivateStoreSellResponse.itemsInInventory.find { it.itemId == woodenArrow.id }
        )
        assertEquals(arrowsInInventoryAmount, woodenArrowInInventory.amount)

        assertEquals(1, itemsForPrivateStoreSellResponse.itemsInStore.size)
        val woodenArrowOnSale = assertNotNull(
            itemsForPrivateStoreSellResponse.itemsInStore.find { it.itemId == woodenArrow.id }
        )
        assertEquals(arrowsForSaleAmount, woodenArrowOnSale.amount)
    }

    @Test
    fun shouldFailStartingPrivateStoreSellNotEnoughItemsToSell(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        //Create our goods
        val arrowsAmount = 1000
        val arrowPrice = 2
        val woodenArrow = createTestItem(WoodenArrow.id, character, arrowsAmount)

        //Open our little store!
        val exception = assertThrows<IllegalArgumentException> {
            withContext(context) {
                privateStoreService.startPrivateStoreSell(PrivateStoreSellStartRequest(
                    packageSale = false,
                    items = listOf(RequestedToSellItem(woodenArrow.id, arrowsAmount + 2, arrowPrice))
                ))
            }
        }

        assertTrue(
            exception.message!!.startsWith("Not enough Arrow"),
            "Exception message should be 'Not enough Arrow'"
        )
    }

    @Test
    fun shouldFailStartingPrivateStoreSellSeveralSlotsWithSameItem(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        //Create our goods
        val arrowsAmount = 1000
        val arrowPrice = 2
        val woodenArrow = createTestItem(WoodenArrow.id, character, arrowsAmount)

        //Open our little store!
        val exception = assertThrows<IllegalArgumentException> {
            withContext(context) {
                privateStoreService.startPrivateStoreSell(PrivateStoreSellStartRequest(
                    packageSale = false,
                    items = listOf(
                        RequestedToSellItem(woodenArrow.id, arrowsAmount / 2, arrowPrice),
                        RequestedToSellItem(woodenArrow.id, arrowsAmount / 2, arrowPrice)
                    )
                ))
            }
        }

        assertTrue(
            exception.message!!.startsWith("Several slots cannot refer to the same item!"),
            "Exception message should be 'Several slots cannot refer to the same item!'"
        )
    }

    @Test
    fun shouldFailStartingPrivateStoreSellTooManySlots(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        //Create our goods
        val amount = 1000
        val price = 2
        val woodenArrow = createTestItem(WoodenArrow.id, character, amount)
        val boneArrow = createTestItem(BoneArrow.id, character, amount)
        val demonSplinter = createTestItem(DemonSplinter.id, character)
        val heavensDivider = createTestItem(HeavensDivider.id, character)
        val duals = createTestItem(TallumBladeDarkLegionsEdge.id, character)

        //Open our little store!
        withContext(context) {
            privateStoreService.startPrivateStoreSell(PrivateStoreSellStartRequest(
                packageSale = false,
                items = listOf(
                    RequestedToSellItem(woodenArrow.id, amount, price),
                    RequestedToSellItem(boneArrow.id, amount, price),
                    RequestedToSellItem(demonSplinter.id, 1, price),
                    RequestedToSellItem(heavensDivider.id, 1, price),
                    RequestedToSellItem(duals.id, 1, price)
                )
            ))
        }
        assertIs<SystemMessageResponse.YouHaveExceededPrivateStoreQuantity>(context.pullResponse())
    }

    @Test
    fun shouldFailStartingPrivateStoreSellNotSellableItems(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        //Create our goods
        val amount = 1000
        val price = 2
        val adena = createTestItem(Adena.id, character, amount)

        //Open our little store!
        val exception = assertThrows<IllegalArgumentException>{
            withContext(context) {
                privateStoreService.startPrivateStoreSell(PrivateStoreSellStartRequest(
                    packageSale = false,
                    items = listOf(RequestedToSellItem(adena.id, amount, price))
                ))
            }
        }

        assertContains(exception.message!!, "is trying to sell non-sellable item")
    }

    @Test
    fun shouldStopPrivateStore(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        //Create our goods
        val arrowsForSaleAmount = 300
        val arrowsInInventoryAmount = 700
        val arrowPrice = 2
        val woodenArrow = createTestItem(
            WoodenArrow.id, character, arrowsForSaleAmount+arrowsInInventoryAmount
        )

        character.posture = Posture.SITTING
        character.privateStore = PrivateStore.Sell(
            title = "Wooden arrows - cheap and cheerful",
            items = listOf(woodenArrow.toItemOnSale(arrowPrice, arrowsForSaleAmount)),
            packageSale = true
        )

        //Get items for private store
        withContext(context) { withContext(context) { privateStoreService.stopPrivateStore() }}

        //Check responses
        val changePostureResponse = assertIs<ChangePostureResponse>(context.pullResponse())
        assertEquals(Posture.STANDING, changePostureResponse.posture)

        val characterInfoResponse = assertIs<FullCharacterResponse>(context.pullResponse())
        assertNull(characterInfoResponse.character.privateStore)
    }

    @Test
    fun shouldOpenOtherCharactersPrivateStore(): Unit = runBlocking {
        //Create our character
        val character = createTestCharacter()
        val context = sessionContextOf(character.id)!!

        //Create our goods
        val arrowsForSaleAmount = 300
        val arrowsInInventoryAmount = 700
        val arrowPrice = 2
        val woodenArrow = createTestItem(
            WoodenArrow.id, character, arrowsForSaleAmount+arrowsInInventoryAmount
        )

        character.posture = Posture.SITTING
        character.privateStore = PrivateStore.Sell(
            title = "Wooden arrows - cheap and cheerful",
            items = listOf(woodenArrow.toItemOnSale(arrowPrice, arrowsForSaleAmount)),
            packageSale = true
        )

        //Create customer
        val customerCharacter = createTestCharacter(name = "Customer")
        val customerContext = sessionContextOf(customerCharacter.id)!!

        //Get items for private store
        withContext(context) { withContext(customerContext) { privateStoreService.showPrivateStoreOf(character) }}

        //Check responses
        val response = assertIs<ShowPrivateStoreSellResponse>(customerContext.pullResponse())
        assertEquals(character.id, response.ownerId)
        assertTrue(response.packageSale, "Package sale must be true")
        assertEquals((character.privateStore as? PrivateStore.Sell)?.items?.values, response.items)
    }

    @Test
    @Suppress("LongMethod")
    fun shouldSuccessfullyBuyItemsFromPrivateStore(): Unit = runBlocking {
        // Create seller
        val seller = createTestCharacter(name = "Seller")
        val sellerContext = sessionContextOf(seller.id)!!

        // Create goods for our store
        val arrowsAmount = 1000
        val arrowPrice = 2
        val demonSplinterPrice = 50000

        val woodenArrow = createTestItem(WoodenArrow.id, seller, arrowsAmount)
        val demonSplinter = createTestItem(DemonSplinter.id, seller)

        // Create store
        seller.posture = Posture.SITTING
        seller.privateStore = PrivateStore.Sell(
            title = "Test shop",
            items = listOf(
                woodenArrow.toItemOnSale(arrowPrice),
                demonSplinter.toItemOnSale(demonSplinterPrice)
            ),
            packageSale = false
        )

        // Create customer
        val buyer = createTestCharacter(name = "Buyer")
        val buyerContext = sessionContextOf(buyer.id)!!

        // Create customer's adena
        val initialBuyerAdena = 1000000
        createTestItem(Adena.id, buyer, initialBuyerAdena)

        // Let's buy some arrows!
        val arrowsToBuyAmount = 600

        withContext(buyerContext) {
            privateStoreService.buyInPrivateStore(PrivateStoreSellBuyInRequest(
                storeOwnerId = seller.id,
                items = listOf(
                    RequestedToSellItem(woodenArrow.id, arrowsToBuyAmount, arrowPrice),
                    RequestedToSellItem(demonSplinter.id, 1, 50000)
                )
            ))
        }


        val totalPrice = arrowsToBuyAmount * arrowPrice + demonSplinterPrice


        // Check buyer's responses
        val buyerSystemMessageArrows = assertIs<SystemMessageResponse.YouHavePurchasedStackable>(
            buyerContext.pullResponse())
        assertEquals(arrowsToBuyAmount, buyerSystemMessageArrows.amount)
        assertEquals(WoodenArrow.id, buyerSystemMessageArrows.item.templateId)

        val buyerSystemMessageDemonSplinter = assertIs<SystemMessageResponse.YouHavePurchasedNonStackable>(
            buyerContext.pullResponse())
        assertEquals(1, buyerSystemMessageDemonSplinter.item.amount)
        assertEquals(DemonSplinter.id, buyerSystemMessageDemonSplinter.item.templateId)

        //Check items responses
        val buyerUpdateItemsResponse = assertIs<UpdateItemsResponse>(buyerContext.pullResponse())
        assertEquals(3, buyerUpdateItemsResponse.operations.size)

        // Check adena update
        val buyerAdenaOperation = buyerUpdateItemsResponse.operations
            .find { it.item.templateId == Adena.id }
        assertNotNull(buyerAdenaOperation)
        assertEquals(UpdateItemOperation.MODIFY, buyerAdenaOperation.operation)
        assertEquals(initialBuyerAdena - totalPrice, buyerAdenaOperation.item.amount)

        // Check items update
        val buyerArrowOperation = buyerUpdateItemsResponse.operations
            .find { it.item.templateId == WoodenArrow.id }

        assertNotNull(buyerArrowOperation)
        assertEquals(UpdateItemOperation.ADD, buyerArrowOperation.operation)
        assertEquals(arrowsToBuyAmount, buyerArrowOperation.item.amount)

        val buyerSplinterOperation = buyerUpdateItemsResponse.operations
            .find { it.item.templateId == DemonSplinter.id }
        assertNotNull(buyerSplinterOperation)
        assertEquals(UpdateItemOperation.ADD, buyerSplinterOperation.operation)
        assertEquals(1, buyerSplinterOperation.item.amount)

        // Check buyer's weight change
        val buyerUpdateStatus = assertIs<UpdateStatusResponse>(buyerContext.pullResponse())
        assertContains(buyerUpdateStatus.attributes, StatusAttribute.CUR_LOAD)

        // Check seller's responses
        val sellerSystemMessageArrows = assertIs<SystemMessageResponse.OtherHasPurchasedStackable>(
            sellerContext.pullResponse())
        assertEquals(buyer.name, sellerSystemMessageArrows.customerName)
        assertEquals(arrowsToBuyAmount, sellerSystemMessageArrows.amount)
        assertEquals(WoodenArrow.id, sellerSystemMessageArrows.item.templateId)

        val sellerSystemMessageDemonSplinter = assertIs<SystemMessageResponse.OtherHasPurchasedNonStackable>(
            sellerContext.pullResponse())
        assertEquals(buyer.name, sellerSystemMessageDemonSplinter.customerName)
        assertEquals(1, sellerSystemMessageDemonSplinter.item.amount)
        assertEquals(DemonSplinter.id, sellerSystemMessageDemonSplinter.item.templateId)

        val sellerUpdateItems = assertIs<UpdateItemsResponse>(sellerContext.pullResponse())
        assertEquals(3, sellerUpdateItems.operations.size)

        // Check seller's adena update
        val sellerAdenaOperation = sellerUpdateItems.operations.find { it.item.templateId == Adena.id }
        assertNotNull(sellerAdenaOperation)
        assertEquals(UpdateItemOperation.ADD, sellerAdenaOperation.operation)
        assertEquals(totalPrice, sellerAdenaOperation.item.amount)

        // Check seller's item updates
        val sellerArrowOperation = sellerUpdateItems.operations
            .find { it.item.templateId == WoodenArrow.id }
        assertNotNull(sellerArrowOperation)
        assertEquals(UpdateItemOperation.MODIFY, sellerArrowOperation.operation)
        assertEquals(arrowsAmount - arrowsToBuyAmount, sellerArrowOperation.item.amount)

        val sellerSplinterOperation = sellerUpdateItems.operations
            .find { it.item.templateId == DemonSplinter.id }
        assertNotNull(sellerSplinterOperation)
        assertEquals(UpdateItemOperation.REMOVE, sellerSplinterOperation.operation)

        val sellerUpdateStatus = assertIs<UpdateStatusResponse>(sellerContext.pullResponse())
        assertContains(sellerUpdateStatus.attributes, StatusAttribute.CUR_LOAD)

        transaction {
            // Check seller adena at database
            val sellerAdena = ItemEntity.findAllByOwnerIdAndTemplateId(seller.id, Adena.id).firstOrNull()
            assertNotNull(sellerAdena)
            assertEquals(totalPrice, sellerAdena.amount)

            // Check buyer adena at database
            val remainingBuyerAdena = ItemEntity.findAllByOwnerIdAndTemplateId(buyer.id, Adena.id).firstOrNull()
            assertNotNull(remainingBuyerAdena)
            assertEquals(initialBuyerAdena - totalPrice, remainingBuyerAdena.amount)

            // Check items at database
            val sellerArrow = ItemEntity.findAllByOwnerIdAndTemplateId(seller.id, WoodenArrow.id).firstOrNull()
            assertNotNull(sellerArrow)
            assertEquals(arrowsAmount - arrowsToBuyAmount, sellerArrow.amount)

            val buyerArrow = ItemEntity.findAllByOwnerIdAndTemplateId(buyer.id, WoodenArrow.id).firstOrNull()
            assertNotNull(buyerArrow)
            assertEquals(arrowsToBuyAmount, buyerArrow.amount)

            val buyerSplinter = ItemEntity.findAllByOwnerIdAndTemplateId(buyer.id, DemonSplinter.id).firstOrNull()
            assertNotNull(buyerSplinter)
            assertEquals(1, buyerSplinter.amount)
        }
    }

    @Test
    fun shouldFailToBuyWhenNotEnoughAdena(): Unit = runBlocking {
        // Create seller and customer
        val seller = createTestCharacter(name = "Seller")

        val buyer = createTestCharacter(name = "Buyer")
        val buyerContext = sessionContextOf(buyer.id)!!

        // Create goods
        val woodenArrow = createTestItem(WoodenArrow.id, seller, 1000)
        val arrowPrice = 1000

        // Create customer aden (lesser than price)
        createTestItem(Adena.id, buyer, 500)

        // Create store
        seller.posture = Posture.SITTING
        seller.privateStore = PrivateStore.Sell(
            title = "Test shop",
            items = listOf(woodenArrow.toItemOnSale(arrowPrice)),
            packageSale = false
        )

        // Try to buy
        withContext(buyerContext) {
            privateStoreService.buyInPrivateStore(PrivateStoreSellBuyInRequest(
                storeOwnerId = seller.id,
                items = listOf(RequestedToSellItem(woodenArrow.id, 1, arrowPrice))
            ))
        }

        // Check responses
        assertIs<SystemMessageResponse.NotEnoughAdena>(buyerContext.pullResponse())
        assertIs<ActionFailedResponse>(buyerContext.pullResponse())
    }

    @Test
    fun shouldFailToBuyMoreThanOnSale(): Unit = runBlocking {
        // Create seller and buyer
        val seller = createTestCharacter(name = "Seller")

        val buyer = createTestCharacter(name = "Buyer")
        val buyerContext = sessionContextOf(buyer.id)!!

        // Create goods
        val arrowsAmount = 1000
        val woodenArrow = createTestItem(WoodenArrow.id, seller, arrowsAmount)
        val arrowPrice = 2

        // Create store
        seller.posture = Posture.SITTING
        seller.privateStore = PrivateStore.Sell(
            title = "Test shop",
            //Sell just half of arrows we have
            items = listOf(woodenArrow.toItemOnSale(arrowPrice, arrowsAmount / 2)),
            packageSale = false
        )

        // Create customer's adena
        createTestItem(Adena.id, buyer, 1000000)

        // Buy (more than store has)
        withContext(buyerContext) {
            privateStoreService.buyInPrivateStore(PrivateStoreSellBuyInRequest(
                storeOwnerId = seller.id,
                items = listOf(RequestedToSellItem(woodenArrow.id, arrowsAmount - 2, arrowPrice))
            ))
        }

        // Check
        assertIs<ActionFailedResponse>(buyerContext.pullResponse())

        transaction {
            val sellerArrow = ItemEntity.findAllByOwnerIdAndTemplateId(seller.id, WoodenArrow.id).firstOrNull()
            assertNotNull(sellerArrow)
            assertEquals(arrowsAmount, sellerArrow.amount)

            val buyerArrow = ItemEntity.findAllByOwnerIdAndTemplateId(buyer.id, WoodenArrow.id).firstOrNull()
            assertNull(buyerArrow)
        }
    }

}
