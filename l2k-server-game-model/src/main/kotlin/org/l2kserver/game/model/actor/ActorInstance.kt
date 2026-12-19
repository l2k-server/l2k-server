package org.l2kserver.game.model.actor

import org.l2kserver.game.model.actor.position.Heading
import org.l2kserver.game.model.actor.position.Position
import org.l2kserver.game.model.item.WeaponType
import org.l2kserver.game.model.skill.effect.TemporalAbnormalEffect
import org.l2kserver.game.model.stats.BasicStats
import org.l2kserver.game.model.stats.CombatStats
import kotlin.math.abs

/**
 * Game actor (npc, monster, player character, etc.)
 *
 * @property stats Actor's battle characteristics
 * @property basicStats Actor's basic characteristics (STR, DEX, CON, etc.)
 * @property name Actor's name
 * @property level Actor's level
 * @property position Actor's position in game world
 * @property heading Actor's sight direction
 * @property currentHp Actor's current HP
 * @property currentMp Actor's current MP
 * @property moveType This actor's moving mode (sitting, walking, or running)
 * @property isImmobilized True if character cannot move
 * @property isParalyzed Is this actor paralyzed (cannot move or act)
 * @property weaponType This actor's weapon type
 * @property hasShield Does this actor have equipped shield
 * @property isFighting Is this actor in fighting stance
 * @property isMoving Is this actor running
 * @property targetId This actor's target id
 * @property targetedBy IDs of actors, who target this actor
 * @property temporalEffects Buffs and debuffs, applied to this actor
 */
interface ActorInstance: GameWorldObject {
    override val id: Int
    override val position: Position
    override val collisionBox: CollisionBox
    val stats: CombatStats
    val basicStats: BasicStats
    val name: String
    val level: Int
    val heading: Heading
    val currentHp: Int
    val currentMp: Int
    val moveType: MoveType
    val isImmobilized: Boolean
    val isParalyzed: Boolean
    val weaponType: WeaponType?
    val hasShield: Boolean
    val isFighting: Boolean
    val isMoving: Boolean
    val targetId: Int?
    val targetedBy: Set<ActorInstance>
    val temporalEffects: Collection<TemporalAbnormalEffect>

    /** Checks if actor can be attacked by [other] without forcing */
    fun isEnemyOf(other: ActorInstance): Boolean

    /** Is actor running now */
    val isRunning: Boolean get() = isMoving && moveType == MoveType.RUN

    /** Check if actor is behind other actor */
    fun isBehind(other: ActorInstance): Boolean {
        if (position.x == other.position.x && position.y == other.position.y) return false

        val deltaHeading = abs(other.position.headingTo(position).deltaTo(other.heading))
        return deltaHeading >= BACK_BOUNDARY
    }

    /** Check if actor is on side of other actor */
    fun isOnSideOf(other: ActorInstance): Boolean {
        if (position.x == other.position.x && position.y == other.position.y) return false

        val deltaHeading = abs(other.position.headingTo(position).deltaTo(other.heading))
        return deltaHeading in (FRONT_BOUNDARY + 1) ..< BACK_BOUNDARY
    }

    /** Is this actor dead */
    fun isDead() = this.currentHp <= 0

    private companion object {
        /** 45° in Heading units: 65536 / 8 */
        private const val FRONT_BOUNDARY = 8192

        /** 135° in Heading units: 65536 * 3 / 8 */
        private const val BACK_BOUNDARY = 24576
    }
}

/** Actors moving mode */
enum class MoveType {
    WALK,
    RUN
}
