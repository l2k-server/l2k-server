package org.l2kserver.game.model.actor.npc.ai

import org.l2kserver.game.model.actor.ActorInstance
import org.l2kserver.game.model.actor.position.Position

/**
 * Some action, that NPC wants to do.
 */
sealed interface AiDesire {

    /** Intention to say something. */
    @JvmInline
    value class Say(val message: String) : AiDesire

    /** Intention to move somewhere. */
    @JvmInline
    value class Move(val position: Position) : AiDesire

    /** Intention to attack target. */
    @JvmInline
    value class Attack(val target: ActorInstance) : AiDesire
}
