package org.l2kserver.game.handler.dto.response

import org.l2kserver.game.extensions.forEachNotNull
import org.l2kserver.game.extensions.littleEndianByteArray
import org.l2kserver.game.extensions.putUTF16String
import org.l2kserver.game.extensions.putUByte
import org.l2kserver.game.model.item.ItemInstance
import org.l2kserver.game.model.item.ShotInstance
import org.l2kserver.game.model.skill.ActiveSkillInstance
import org.l2kserver.game.model.skill.SkillInstance

private const val SYSTEM_MESSAGE_RESPONSE_PACKET_ID: UByte = 100u

open class SystemMessageResponse private constructor(
    val systemMessageId: Int,
    private vararg val placeholders: Any?
) : ResponsePacket {

    companion object {

        fun youHavePurchased(item: ItemInstance, sellerName: String, amount: Int) = when {
            item.isStackable -> YouHavePurchasedStackable(sellerName, item, amount)
            !item.isStackable && item.enchantLevel > 0 -> YouHavePurchasedEnchanted(sellerName, item)
            else -> YouHavePurchasedNonStackable(sellerName, item)
        }

        fun otherHasPurchased(customerName: String, item: ItemInstance, amount: Int) = when {
            item.isStackable -> OtherHasPurchasedStackable(customerName, item, amount)
            !item.isStackable && item.enchantLevel > 0 -> OtherHasPurchasedEnchanted(customerName, item)
            else -> OtherHasPurchasedNonStackable(customerName, item)
        }
    }

    /** Custom system message */
    constructor(message: Any): this(systemMessageId = 614, message.toString())

    /** Message: "Your target is out of range." */
    data object TargetOutOfRange: SystemMessageResponse(systemMessageId = 22)

    /** Message: "Welcome to the World of Lineage II." */
    data object Welcome: SystemMessageResponse(systemMessageId = 34)

    /** Message: "You have equipped your [item]" */
    data class EquipItem(val item: ItemInstance): SystemMessageResponse(systemMessageId = 49, item)

    /** Message: "[item] has been disarmed" */
    data class DisarmItem(val item: ItemInstance): SystemMessageResponse(systemMessageId = 417, item)

    /** Message: "This item cannot be discarded" */
    data object CannotDiscardItem: SystemMessageResponse(systemMessageId = 98)

    /** Message: "[item] cannot be used due to unsuitable terms."*/
    data class ItemCannotBeUsed(val item: ItemInstance): SystemMessageResponse(systemMessageId = 113, item)

    /** Message: While operating a private store or workshop, you cannot discard, destroy, or trade an item. */
    data object CannotDiscardDestroyOrTradeWhileInShop: SystemMessageResponse(systemMessageId = 1065)

    /** Message: "You cannot restart while in combat" */
    data object CannotRestartInCombat: SystemMessageResponse(systemMessageId = 102)

    /** Message: "Your shield defense has succeeded" */
    data object ShieldDefenceSuccessful: SystemMessageResponse(systemMessageId = 111)

    /** Message: "Your target cannot be found." */
    data object TargetCannotBeFound: SystemMessageResponse(systemMessageId = 50)

    /** Message: "You cannot use this on yourself." */
    data object CannotUseThisOnYourself: SystemMessageResponse(systemMessageId = 51)

    /** Message: "That is the incorrect target" */
    data object IncorrectTarget: SystemMessageResponse(systemMessageId = 144)

    /** Message: "Select target." */
    data object YouMustSelectTarget: SystemMessageResponse(systemMessageId = 242)

    /** Message: "That is too far from you to discard" */
    data object TooFarToDiscard: SystemMessageResponse(systemMessageId = 151)

    /** Message: "Attention: [characterName] picked up [item]" */
    data class AttentionPlayerPickedUp(
        val characterName: String, val item: ItemInstance
    ): SystemMessageResponse(systemMessageId = 1533, characterName, item)

    /** Message: "You have obtained $itemName" */
    data class YouHaveObtained(val item: ItemInstance): SystemMessageResponse(systemMessageId = 30, item)

    /** Message: "You hit [damage] damage." */
    data class YouHit(val damage: Int): SystemMessageResponse(systemMessageId = 35, damage)

    /** Message: "[actorName] hit you for [damage] damage." */
    data class YouWereHitBy(
        val actorName: String, val damage: Int
    ): SystemMessageResponse(systemMessageId = 36, actorName, damage)

    /** Message: "You carefully nock an arrow" */
    data object YouCarefullyNockAnArrow: SystemMessageResponse(systemMessageId = 41)

    /** Message: "You have avoided [attackerName]'s attack" */
    data class YouHaveAvoidedAttackOf(val attackerName: String) :
        SystemMessageResponse(systemMessageId = 42, attackerName)

    /** Message: "You have missed" */
    data object YouMissed: SystemMessageResponse(systemMessageId = 43)

    /** Message: "Critical hit!" */
    data object CriticalHit: SystemMessageResponse(systemMessageId = 44)

    /** Message: "Magic Critical hit!" */
    data object MagicCriticalHit: SystemMessageResponse(systemMessageId = 1280)

    /** Message: "Your attack has failed" */
    data object AttackFailed: SystemMessageResponse(systemMessageId = 158)

    /** Message: "[targetName] has resisted your [skill]." */
    data class HasResisted(val targetName: String, val skill: ActiveSkillInstance): SystemMessageResponse(
        systemMessageId = 139, targetName, skill)

    /** Message: You have resisted [of]'s magic. */
    data class YouHaveResistedMagic(val of: String): SystemMessageResponse(
        systemMessageId = 159, of
    )

    /** Message: "You use [skill]" */
    data class YouUse(val skill: ActiveSkillInstance): SystemMessageResponse(
        systemMessageId = 46, skill)

    /** Message: "You have earned [exp] experience and [sp] SP" */
    data class YouHaveEarnedExpAndSp(val exp: Int, val sp: Int): SystemMessageResponse(
        systemMessageId = 95, exp, sp)

    /** Message: "Over-hit!" */
    data object OverHit: SystemMessageResponse(systemMessageId = 361)

    /** Message: "You have acquired [bonusExp] bonus experience from a successful over-hit."*/
    data class YouHaveAcquiredExpForOverHit(val bonusExp: Int): SystemMessageResponse(systemMessageId = 362, bonusExp)

    /** Message: "Your level has increased!" */
    data object YourLevelHasIncreased: SystemMessageResponse(systemMessageId = 96)

    /**  Message: "You have exceeded the quantity that can be inputted." */
    data object YouHaveExceededPrivateStoreQuantity: SystemMessageResponse(systemMessageId = 1036)

    /** Message: Not enough HP. */
    data object NotEnoughHp: SystemMessageResponse(systemMessageId = 23)

    /**  Message: "Not enough MP." */
    data object NotEnoughMp: SystemMessageResponse(systemMessageId = 24)

    /** Message: "You have run out of arrows."*/
    data object NotEnoughArrows: SystemMessageResponse(systemMessageId = 112)

    /** Message: "You do not have enough adena."*/
    data object NotEnoughAdena: SystemMessageResponse(systemMessageId = 279)

    /** Message: "Incorrect item count" */
    data object NotEnoughItems: SystemMessageResponse(systemMessageId = 351)

    /** Message: "[customerName] purchased [item]." */
    data class OtherHasPurchasedNonStackable(val customerName: String, val item: ItemInstance): SystemMessageResponse(
        systemMessageId = 378, customerName, item
    )

    /** Message: "[customerName] purchased +[item.item.enchantLevel][item]." */
    data class OtherHasPurchasedEnchanted(val customerName: String, val item: ItemInstance): SystemMessageResponse(
        systemMessageId = 379, customerName, item.enchantLevel, item
    )

    /** Message: "[customerName] purchased [amount] [item]." */
    data class OtherHasPurchasedStackable(
        val customerName: String, val item: ItemInstance, val amount: Int
    ): SystemMessageResponse(systemMessageId = 380, customerName, item, amount)

    /** Message: "You have purchased [item] from [sellerName]."*/
    data class YouHavePurchasedNonStackable(val sellerName: String, val item: ItemInstance): SystemMessageResponse(
        systemMessageId = 559, sellerName, item
    )

    /** Message: "You have purchased +[item.item.enchantLevel][item] from [sellerName]."*/
    data class YouHavePurchasedEnchanted(val sellerName: String, val item: ItemInstance): SystemMessageResponse(
        systemMessageId = 560, sellerName, item.enchantLevel, item
    )

    /** Message: "You have purchased [amount] [item] from [sellerName]."*/
    data class YouHavePurchasedStackable(
        val sellerName: String, val item: ItemInstance, val amount: Int
    ): SystemMessageResponse(systemMessageId = 561, sellerName, item, amount)

    /** Message: "You are already trading with someone." */
    data object YouAreAlreadyTrading: SystemMessageResponse(systemMessageId = 142)

    /** Message: You have requested a trade with [partnerName] */
    data class YouHaveRequestedTrade(val partnerName: String): SystemMessageResponse(
        systemMessageId = 118, partnerName
    )

    /** Message: [partnerName] has denied your request to trade. */
    data class DeniedTradeRequest(val partnerName: String): SystemMessageResponse(
        systemMessageId = 119, partnerName
    )

    /** Message: You begin trading with [partnerName]. */
    data class YouBeginTrading(val partnerName: String): SystemMessageResponse(
        systemMessageId = 120, partnerName
    )

    /** Message: [partnerName] has confirmed the trade. */
    data class ConfirmedTrade(val partnerName: String): SystemMessageResponse(
        systemMessageId = 121, partnerName
    )

    /** Message: Your trade is successful. */
    data object TradeSuccessful: SystemMessageResponse(systemMessageId = 123)

    /** Message: [partnerName] has canceled the trade. */
    data class CancelledTrade(val partnerName: String): SystemMessageResponse(
        systemMessageId = 124, partnerName
    )
    /** Message: [characterName] is busy. Please try again later. */
    data class IsBusy(val characterName: String): SystemMessageResponse(
        systemMessageId = 153, characterName
    )

    /**
     * If item was not enchanted before - message: "Your [item] has been successfully enchanted.",
     * if it already was - "Your +[Item.enchantLevel][item] has been successfully enchanted."
     **/
    data class YourItemHasBeenSuccessfullyEnchanted(val item: ItemInstance): SystemMessageResponse(
        systemMessageId = if (item.enchantLevel > 1) 63 else 62,
        if (item.enchantLevel > 1) item.enchantLevel - 1 else null,
        item
    )

    /**
     * If item was not enchanted before - message: "The enchantment has failed! Your [item] has been crystallized.",
     * if it already was - "The enchantment has failed! +[Item.enchantLevel][item] has been crystallized."
     */
    data class EnchantmentFailed(val item: ItemInstance): SystemMessageResponse(
        systemMessageId = if (item.enchantLevel > 1) 65 else 64,
        if (item.enchantLevel > 1) item.enchantLevel else null,
        item
    )

    /** Message: Failed in Blessed Enchant. The enchant value of the item became 0. */
    data object BlessedEnchantmentFailed: SystemMessageResponse(systemMessageId = 1517)

    /** Message: You have canceled the enchanting process. */
    data object EnchantmentCancelled: SystemMessageResponse(systemMessageId = 423)

    /** Message: Select item to enchant. */
    data object SelectItemToEnchant: SystemMessageResponse(systemMessageId = 303)

    /** Message: Inappropriate enchant conditions.*/
    data object InappropriateEnchantConditions: SystemMessageResponse(systemMessageId = 355)

    /** Message: [skill] is not available at this time: being prepared for reuse. */
    data class IsBeingPreparedForReuse(val skill: SkillInstance): SystemMessageResponse(
        systemMessageId = 48, skill
    )

    /** Message: "The soulshot you are attempting to use does not match the grade of your equipped weapon." */
    data object SoulshotGradeMismatch: SystemMessageResponse(systemMessageId = 337)

    /** Message: "You do not have enough soulshots for that." */
    data object NotEnoughSoulshots: SystemMessageResponse(systemMessageId = 338)

    /** Message: "Cannot use soulshots." */
    data object CannotUseSoulshot: SystemMessageResponse(systemMessageId = 339)

    /** Message: "Power of the spirits enabled." */
    data object SoulshotEnabled: SystemMessageResponse(systemMessageId = 342)

    /** Message: "The Spiritshot does not match the weapon's grade." */
    data object SpiritshotGradeMismatch: SystemMessageResponse(systemMessageId = 530)

    /** Message: "You do not have enough Spiritshots for that." */
    data object NotEnoughSpiritshots: SystemMessageResponse(systemMessageId = 531)

    /** Message: "You may not use Spiritshots." */
    data object CannotUseSpiritshot: SystemMessageResponse(systemMessageId = 532)

    /** Message: "Power of Mana enabled." */
    data object SpiritshotEnabled: SystemMessageResponse(systemMessageId = 533)

    /** Message: "The automatic use of [shot] has been activated" */
    data class AutomaticUseActivated(val shot: ShotInstance): SystemMessageResponse(
        systemMessageId = 1433, shot)

    /** Message: "The automatic use of [shot] has been deactivated" */
    data class AutomaticUseDeactivated(val shot: ShotInstance): SystemMessageResponse(
        systemMessageId = 1434, shot)

    /** Message: [value] CP has been restored. (by [healerName]) */
    data class CpRestored(val value: Int, val healerName: String?): SystemMessageResponse(
        systemMessageId = if (healerName == null) 1405 else 1406,
        healerName, value
    )

    /** Message: [value] HP has been restored. (by [healerName]) */
    data class HpRestored(val value: Int, val healerName: String? = null): SystemMessageResponse(
        systemMessageId = if (healerName == null) 1066 else 1067, 
        healerName, value
    )

    /** Message: [value] MP has been restored. (by [healerName]) */
    data class MpRestored(val value: Int, val healerName: String? = null): SystemMessageResponse(
        systemMessageId = if (healerName == null) 1068 else 1069, healerName, value
    )

    /** Message: You have learned [skill] */
    data class LearnedSkill(val skill: SkillInstance): SystemMessageResponse(
        systemMessageId = 277, skill
    )

    /** Message: Nothing happened. */
    data object NothingHappened: SystemMessageResponse(systemMessageId = 61)

    /** Message: Resurrection has already been proposed. */
    data object ResurrectionAlreadyProposed: SystemMessageResponse(systemMessageId = 1513)

    override val data = littleEndianByteArray {
        putUByte(SYSTEM_MESSAGE_RESPONSE_PACKET_ID)
        putInt(systemMessageId)
        putInt(placeholders.size)

        placeholders.forEachNotNull {
            when (it) {
                is String -> {
                    putInt(PlaceholderType.TEXT)
                    putUTF16String(it)
                }

                is Int -> {
                    putInt(PlaceholderType.NUMBER)
                    putInt(it)
                }

                is ItemInstance -> {
                    putInt(PlaceholderType.ITEM)
                    putInt(it.templateId)
                }

                is SkillInstance -> {
                    putInt(PlaceholderType.SKILL)
                    putInt(it.skillId)
                    putInt(it.skillLevel)
                }

                else -> throw UnsupportedOperationException("Message about ${it::class} cannot be sent")
            }
        }
    }

    override fun toString() =
        "SystemMessageResponse(id=$systemMessageId, placeholders=${placeholders.contentToString()})"
}

private object PlaceholderType {
    const val TEXT = 0
    const val NUMBER = 1
    const val NPC = 2
    const val ITEM = 3
    const val SKILL = 4
    const val ZONE = 7
}
