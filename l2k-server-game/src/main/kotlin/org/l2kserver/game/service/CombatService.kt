package org.l2kserver.game.service

import java.lang.System.currentTimeMillis
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.l2kserver.game.configuration.properties.LevelProperties
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import org.l2kserver.game.extensions.model.actor.toFighting
import org.l2kserver.game.handler.dto.response.AttackResponse
import org.l2kserver.game.handler.dto.response.CancelCastingResponse
import org.l2kserver.game.handler.dto.response.FullCharacterResponse
import org.l2kserver.game.handler.dto.response.GaugeColor
import org.l2kserver.game.handler.dto.response.GaugeResponse
import org.l2kserver.game.handler.dto.response.NpcDiedResponse
import org.l2kserver.game.handler.dto.response.PlayerDiedResponse
import org.l2kserver.game.handler.dto.response.PvPStatusResponse
import org.l2kserver.game.handler.dto.response.SystemMessageResponse
import org.l2kserver.game.handler.dto.response.UpdateItemsResponse
import org.l2kserver.game.handler.dto.response.UpdateStatusResponse
import org.l2kserver.game.model.actor.ActorInstance
import org.l2kserver.game.model.actor.Intention
import org.l2kserver.game.model.actor.MutableActorInstance
import org.l2kserver.game.model.actor.NpcInstanceImpl
import org.l2kserver.game.model.actor.PlayerCharacterInstanceImpl
import org.l2kserver.game.extensions.toInt
import org.l2kserver.game.model.actor.npc.NpcState
import org.l2kserver.game.model.item.WeaponType
import org.l2kserver.game.model.skill.effect.DamageEffect
import org.l2kserver.game.model.skill.ActiveSkillInstance
import org.l2kserver.game.network.session.send
import org.l2kserver.game.network.session.sendTo
import org.l2kserver.game.state.GameWorld
import org.springframework.context.annotation.Lazy
import org.springframework.stereotype.Service
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.time.Duration.Companion.milliseconds

private const val DELAY_BETWEEN_ATTACKS_BASE = 470_000L
private const val BOW_REUSE_DELAY = 499_500L
private const val ARROW_SPEED_PER_MS = 0.9

/** Service to handle fighting stuff - auto attacks, damage, etc. */
@Service
class CombatService(
    private val actorStateService: ActorStateService,
    @param:Lazy private val npcService: NpcService,
    private val rewardService: RewardService,
    private val itemService: ItemService,
    private val levelProperties: LevelProperties,

    override val gameWorld: GameWorld
) : AbstractService() {

    override val log = KotlinLogging.logger(javaClass.name)

    /** Key - actor ID, value - time when actor can hit again */
    private val nextAttackAvailableTimeMap = ConcurrentHashMap<Int, Long>()

    /** Executes single attack **/
    suspend fun attack(attacker: MutableActorInstance, attacked: MutableActorInstance) {
        log.debug { "Started attacking '$attacked' by '$attacker'" }
        if (!attacker.canAttack(attacked)) return

        try {
            val requiredDistance = (attacker.stats.attackRange + attacked.collisionBox.radius).roundToInt()
            if (!attacker.position.isCloseTo(attacked.position, requiredDistance)) return

            // If next attack is not available, wait for a while and try again
            if ((nextAttackAvailableTimeMap[attacker.id] ?: 0) > currentTimeMillis()) return

            suspendTransaction {
                // Player character must spend mana and arrows for attack (if weapon requires)
                if ((attacker as? PlayerCharacterInstanceImpl)?.spendResources() != false) {
                    when (attacker.weaponType) {
                        WeaponType.BOW -> performBowAttack(attacker, attacked)
                        WeaponType.FIST, WeaponType.DOUBLE_BLADES -> performSimpleAttacks(attacker, attacked, 2)
                        else -> performSimpleAttacks(attacker, attacked, 1)
                    }
                }

                //Enable SS if auto-use soulshot enabled
                (attacker as? PlayerCharacterInstanceImpl)?.autoUsesSoulshot?.let {
                    itemService.useSoulshot(attacker, it)
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) currentCoroutineContext().ensureActive()
            log.error(e) { "An error occurred while attacking target $attacked by $attacker" }
        }
    }

    suspend fun applyDamageEffect(
        attacker: MutableActorInstance, effect: DamageEffect, skill: ActiveSkillInstance? = null
    ) = suspendTransaction {
        val attacked = gameWorld.findActorByIdOrNull(effect.targetId) ?: return@suspendTransaction

        //For double weapon, if target was killed by first hit, or if actor is already killed by smth else
        if (attacked.isDead()) return@suspendTransaction

        log.debug { "$attacker has dealt ${effect.damage} damage to $attacked" }

        // Activate combat stance of attacker
        actorStateService.activateCombatState(attacker)

        // Activate pvp state of attacker if fighters are characters
        if (
            attacker is PlayerCharacterInstanceImpl &&
            attacked is PlayerCharacterInstanceImpl &&
            attacked.karma == 0
        ) {
            actorStateService.activatePvpState(attacker)
        }

        // Activate combat stance of attacked
        if (!attacked.isDead()) actorStateService.activateCombatState(attacked)

        //Store damage for AI and reward ownership
        if (attacked is NpcInstanceImpl) {
            val menace = minOf(effect.damage, attacked.currentHp)
            attacked.state = attacked.state.toFighting(attacker, menace)
        }

        if (effect.isAvoided) {
            sendTo(attacker.id) { SystemMessageResponse.YouMissed }
            sendTo(attacked.id) {
                SystemMessageResponse.YouHaveAvoidedAttackOf(attacker.name)
            }
            return@suspendTransaction
        }

        // Calculate overhit damage.
        if (skill?.overhitPossible == true && attacked is NpcInstanceImpl)
           attacked.overhitDamage = maxOf(effect.damage - attacked.currentHp, 0)

        //If fighters are players, subtract fom CP first
        val damageOnHp = if (attacker is PlayerCharacterInstanceImpl && attacked is PlayerCharacterInstanceImpl) {
            val hitOnHp = -minOf(attacked.currentCp - effect.damage, 0)
            attacked.currentCp = maxOf(0, attacked.currentCp - effect.damage)
            hitOnHp
        } else effect.damage

        val minHpAfterHit = (!effect.isDeathly).toInt()
        attacked.currentHp = maxOf(minHpAfterHit, attacked.currentHp - damageOnHp)

        if (effect.isCritical)
            sendTo(attacker.id) { SystemMessageResponse.CriticalHit }
        if (effect.isMagicCritical)
            sendTo(attacker.id) { SystemMessageResponse.MagicCriticalHit }
        if (effect.isHalfSuccessful)
            sendTo(attacker.id) { SystemMessageResponse.AttackFailed }
        if (skill != null && effect.isFailed)
            sendTo(attacker.id) { SystemMessageResponse.HasResisted(attacked.name, skill) }
        if (effect.isBlocked)
            sendTo(attacked.id) { SystemMessageResponse.ShieldDefenceSuccessful }

        sendTo(attacker.id) { SystemMessageResponse.YouHit(effect.damage) }
        sendTo(attacked.id) {
            SystemMessageResponse.YouWereHitBy(attacker.name, effect.damage)
        }

        if (((attacked as? NpcInstanceImpl)?.overhitDamage ?: 0) > 0) send { SystemMessageResponse.OverHit }

        val updatedStatus = UpdateStatusResponse.currentHpMpCpOf(attacked)
        sendTo(attacked.id) { updatedStatus }
        attacked.targetedBy.forEach { sendTo(it.id) { updatedStatus } }

        if (attacked.isDead()) {
            ((attacker as? NpcInstanceImpl)?.state as? NpcState.Fighting)?.opponents?.remove(attacked)
            rewardService.manageRewards(attacker, attacked)
            killActor(attacked)
        }
    }

    /**
     * Performs [hitAmount] melee attacks.
     *
     * @param attacker Actor,who performs the attack
     * @param attacked Actor, who is a target for this attack
     * @param hitAmount How many hits does the attack contain
     */
    private suspend fun performSimpleAttacks(
        attacker: MutableActorInstance, attacked: MutableActorInstance, hitAmount: Int
    ) {
        log.debug { "$attacker tries to perform $hitAmount attacks on $attacked" }

        val attackDuration = calculateAttackTime(attacker.stats.atkSpd)
        nextAttackAvailableTimeMap[attacker.id] = currentTimeMillis() + attackDuration

        val weapon = (attacker as? PlayerCharacterInstanceImpl)?.inventory?.weapon
        val soulshotUsed = weapon?.soulshotCharged ?: false

        val aoeTargets = getAoeAttackTargets(attacker, attacked)

        val hits = List(hitAmount) {
            val effects = aoeTargets.map {
                DamageEffect.physicalHit(
                    attacker, it, usedSoulshot = soulshotUsed, attackPowerDivider = hitAmount
                )
            }.toMutableList()

            effects.add(
                DamageEffect.physicalHit(
                    attacker, attacked, usedSoulshot = soulshotUsed, attackPowerDivider = hitAmount
                )
            )

            effects
        }

        if (soulshotUsed && hits.flatten().any { !it.isAvoided }) attacker.inventory.weapon?.soulshotCharged = false

        val delayBeforeHit = (attackDuration / (1 + hitAmount)).milliseconds

        broadcastAround(attacker.position) {
            AttackResponse(attacker, hits.flatten(), soulshotUsed)
        }

        //Delay for the time between start of the attack animation and the hit
        delay(delayBeforeHit)

        withContext(currentCoroutineContext() + NonCancellable) {
            hits.forEach { hitEffects ->
                hitEffects.forEach { applyDamageEffect(attacker, it) }
                delay(delayBeforeHit)
            }
        }
    }

    /**
     * Performs bow attack
     *
     * @param attacker Actor,who performs the attack
     * @param attacked Actor, who is a target for this attack
     */
    @Suppress("MagicNumber")
    private suspend fun performBowAttack(attacker: MutableActorInstance, attacked: MutableActorInstance) {
        log.debug { "$attacker tries to hit $attacked by bow" }

        val attackDuration = calculateAttackTime(attacker.stats.atkSpd)
        val reuseDelay = calculateBowAttackReuseTime(attacker.stats.atkSpd)

        send { SystemMessageResponse.YouCarefullyNockAnArrow }

        val usedSoulshot = (attacker as? PlayerCharacterInstanceImpl)?.inventory?.weapon?.soulshotCharged ?: false

        val damageEffect = DamageEffect.physicalHit(attacker, attacked, usedSoulshot = usedSoulshot)
        if (usedSoulshot && !damageEffect.isAvoided) attacker.inventory.weapon?.soulshotCharged = false

        send { GaugeResponse(GaugeColor.RED, (attackDuration + reuseDelay).toInt()) }
        broadcastAround(attacker.position) {
            AttackResponse(attacker, damageEffect, usedSoulshot)
        }

        val delayBeforeHit = attackDuration * 0.7
        val repriseTime = attackDuration * 0.3

        //Delay before launching an arrow
        delay(delayBeforeHit.milliseconds)

        withContext(currentCoroutineContext() + NonCancellable) {
            // Register cooldown
            nextAttackAvailableTimeMap[attacker.id] = (currentTimeMillis() + repriseTime + reuseDelay).roundToLong()
            //Launch an arrow!
            CoroutineScope(currentCoroutineContext() + NonCancellable).launch {
                //Delay for time it takes for the arrow to reach the target
                delay((attacker.position.distanceTo(attacked.position) / ARROW_SPEED_PER_MS).milliseconds)
                applyDamageEffect(attacker, damageEffect)
            }

            //Delay for the time between the hit and the end of the attack animation
            delay(repriseTime.milliseconds)
        }
    }

    /**
     * Finds targets for AoE attacks
     *
     * @param attacker Actor,who performs the attack
     * @param attacked Actor, who is a main target for this attack
     */
    private suspend fun getAoeAttackTargets(
        attacker: MutableActorInstance, attacked: MutableActorInstance
    ): Sequence<MutableActorInstance> {
        val sweepRange = (attacker.stats.attackRange * 1.5).roundToInt()

        return gameWorld
            .findAllActorsNear(attacker, sweepRange)
            .filter { it != attacked && it != attacker }
            .filter { it.isEnemyOf(attacker) && !it.isDead() }
            .filter {
                val headingToMainTarget = attacker.position.headingTo(attacked.position)
                attacker.position.headingTo(it.position).isBetween(
                    headingToMainTarget.toInt() - attacker.stats.aoeHitSpread,
                    headingToMainTarget.toInt() + attacker.stats.aoeHitSpread
                )
            }
            .shuffled()
            .take(attacker.stats.aoeTargetsAmount)
    }

    private fun calculateAttackTime(atkSpd: Int) = DELAY_BETWEEN_ATTACKS_BASE / atkSpd

    private fun calculateBowAttackReuseTime(atkSpd: Int) = BOW_REUSE_DELAY / atkSpd

    /**
     * Kills actor, notifies surrounding players about it, performs required actions on actors death
     * @param actor Actor, who was killed
     */
    private suspend fun killActor(actor: MutableActorInstance) {
        if (actor.intentionQueue.current is Intention.Cast) {
            broadcastAround(actor.position) { CancelCastingResponse(actor.id) }
        }
        actor.intentionQueue.cancel()
        actorStateService.disableCombatState(actor)

        //TODO Noblesse Blessing
        actor.temporalEffects.clear()

        when (actor) {
            is NpcInstanceImpl -> {
                broadcastAround(actor.position) { NpcDiedResponse(actor) }
                npcService.handleNpcDeath(actor)
            }

            is PlayerCharacterInstanceImpl -> {
                broadcastAround(actor.position) { PlayerDiedResponse(actor) }

                val karmaLost = if (actor.karma != 0) {
                    actor.karma = 0

                    log.debug { "$actor was killed, decreased his karma to '${actor.karma}'" }
                    broadcastAround(actor.position) { PvPStatusResponse(actor) }

                    true
                } else false

                val expLoss = calculateExpLoss(actor.level)
                val expLost = if (expLoss > 0) {
                    actor.exp = maxOf(0L, actor.exp - expLoss)
                    actor.expLostAfterDeath = expLoss
                    true
                } else false

                if (karmaLost || expLost)
                    sendTo(actor.id) { FullCharacterResponse(actor) }
            }
        }
    }

    /** Checks if `this` can attack [target] and sends system messages */
    private suspend fun ActorInstance.canAttack(target: ActorInstance) = when {
        this.isParalyzed || this.isDead() -> false
        target.isDead() -> {
            log.debug { "'$target' is dead and cannot be attacked" }
            send { SystemMessageResponse.IncorrectTarget }
            false
        }
        this is NpcInstanceImpl && !target.exists() -> {
            (this.state as? NpcState.Fighting)?.opponents?.remove(target)
            false
        }
        !target.exists() || !this.position.isCloseTo(target.position, charactersPerceptionRadius) -> false
        else -> true
    }

    /**
     * Spends resources for attack
     *
     * @return `true` if resources are spent and attack can be performed, `false` - if not
     */
    private suspend fun PlayerCharacterInstanceImpl.spendResources(): Boolean {
        val weapon = this.inventory.weapon ?: return true

        //Check if player has enough mana
        if (this.currentMp < weapon.manaCost) {
            send { SystemMessageResponse.NotEnoughMp }
            currentCoroutineContext().cancel()
            return false
        }

        //If weapon consumes smth
        weapon.consumes?.let { consumable ->
            val arrows = this.inventory.findAllByTemplateId(consumable.templateId).firstOrNull()
            //Check if player has enough ammo
            if (arrows == null || consumable.amount > arrows.amount) {
                send { SystemMessageResponse.NotEnoughArrows }
                currentCoroutineContext().cancel()
                return false
            }

            //Subtract ammo
            val updatedArrows = this.inventory.reduceAmount(arrows.id, consumable.amount)
            if (updatedArrows == null) send { UpdateItemsResponse().wasDeleted(arrows) }
            else send { UpdateItemsResponse().wasModified(updatedArrows) }
        }

        if (weapon.manaCost != 0) {
            //Subtract mana
            this.currentMp -= weapon.manaCost
            send { UpdateStatusResponse.currentHpMpCpOf(this) }
        }

        return true
    }

    private fun calculateExpLoss(characterLevel: Int): Long {
        val percentage = levelProperties.expLoss.floorEntry(characterLevel).value ?: 0.0

        val minExpForLevel = levelProperties.getRequiredExpForLevel(characterLevel)
        val minExpForNextLevel = levelProperties.getRequiredExpForLevel(characterLevel + 1)
        val totalExpAmountAtLevel = minExpForNextLevel - minExpForLevel
        val expLoss = (totalExpAmountAtLevel * percentage / 100).roundToLong()

        log.debug { "Calculated exp loss is $expLoss ($percentage% of max EXP for level $characterLevel)" }
        return expLoss
    }

}
