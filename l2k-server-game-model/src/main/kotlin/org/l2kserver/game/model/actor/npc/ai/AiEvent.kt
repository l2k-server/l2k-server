package org.l2kserver.game.model.actor.npc.ai

import org.l2kserver.game.model.actor.GameWorldObject

/** Event notification for NPC's AI */
sealed interface AiEvent {

    /**
     * Object has appeared - entered perception zone, was spawned, entered game or was teleported nearby
     */
    @JvmInline
    value class ObjectAppeared(val worldObject: GameWorldObject) : AiEvent
}
