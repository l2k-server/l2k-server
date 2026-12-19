package org.l2kserver.game.model.actor.npc

import org.l2kserver.game.model.actor.ActorInstance
import java.util.concurrent.ConcurrentHashMap

/** Current state of NPC */
sealed interface NpcState {

    /** Npc is currently doing nothing */
    data object Idle: NpcState

    /** Npc is fighting with [opponents] */
    class Fighting : NpcState {
        /** Actors, who fights with NPC. Key - actor, value - his aggro points */
        val opponents: MutableMap<ActorInstance, Int> = ConcurrentHashMap()

        override fun toString() = "Fighting{opponents=$opponents}"
    }
}
