package org.l2kserver.game.model.actor.npc.ai

import org.l2kserver.game.model.actor.GameWorldObject

/**
 * Artificial Intelligence behavior controller for Non-Player Characters.
 */
interface NpcAi {

    /**
     * The radius within which npc notices new [GameWorldObject]s
     * Default: 0
     */
    fun perceptionRadius() = 0

    /**
     * Called every tick
     * @param events Events that happened since previous call
     */
    fun onTick(events: List<AiEvent>): Iterable<AiDesire>
}
