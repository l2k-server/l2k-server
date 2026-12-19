package org.l2kserver.game.service

import io.github.oshai.kotlinlogging.KotlinLogging
import org.l2kserver.game.handler.dto.request.UserCommand
import org.l2kserver.game.handler.dto.request.UserCommandRequest
import org.l2kserver.game.handler.dto.response.SystemMessageResponse
import org.l2kserver.game.model.map.TownRegistry
import org.l2kserver.game.network.session.send
import org.l2kserver.game.network.session.sessionContext
import org.l2kserver.game.state.GameWorld
import org.springframework.stereotype.Service

@Service
class UserCommandService(
    override val gameWorld: GameWorld
) : AbstractService() {

    override val log = KotlinLogging.logger(javaClass.name)

    suspend fun handleUserCommand(request: UserCommandRequest) {
        val context = sessionContext()
        log.debug { "Got command '${request.command}' of user with 'session' ${context.sessionId}" }

        when (request.command) {
            UserCommand.LOC -> handleLocCommand()
            else -> send { SystemMessageResponse("Got command '${request.command}'") }
        }
    }

    suspend fun handleLocCommand() {
        val context = sessionContext()
        val position = gameWorld.findCharacterById(context.getCharacterId()).position

        val closestTown = TownRegistry.findClosestByPosition(position)

        send {
            SystemMessageResponse(
                "Current location: ${position.x}, ${position.y}, ${position.z}" +
                        if (closestTown != null) " (Near ${closestTown.name})" else ""
            )
        } //TODO Use special SystemMessageResponse
    }

}
