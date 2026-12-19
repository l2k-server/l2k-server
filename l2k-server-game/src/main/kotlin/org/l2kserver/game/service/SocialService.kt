package org.l2kserver.game.service

import io.github.oshai.kotlinlogging.KotlinLogging
import org.l2kserver.game.handler.dto.request.ChatMessageRequest
import org.l2kserver.game.handler.dto.response.ChatMessageResponse
import org.l2kserver.game.handler.dto.response.SystemMessageResponse
import org.l2kserver.game.handler.dto.ChatTab
import org.l2kserver.game.extensions.forEachMatching
import org.l2kserver.game.model.map.TownRegistry
import org.l2kserver.game.network.session.send
import org.l2kserver.game.network.session.sendTo
import org.l2kserver.game.network.session.sessionContext
import org.l2kserver.game.state.GameWorld
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service

/**
 * Works on characters' social activities - talking, emotions, etc.
 */
@Service
class SocialService(
    override val gameWorld: GameWorld,

    @param:Value($$"${chat.general_chat_range}") private val generalChatRange: Int,
): AbstractService() {

    override val log = KotlinLogging.logger(javaClass.name)

    suspend fun handleChatMessageRequest(request: ChatMessageRequest) {
        val speaker = gameWorld.findActorById(sessionContext().getCharacterId())
        log.debug { "Player '$speaker' tries to say '${request.message}'" }

        if (request.message.isBlank()) return
        //TODO Check chat banned and censorship

        val response = ChatMessageResponse(
            speakerId = speaker.id,
            chatTab = request.chatTab,
            speakerName = speaker.name,
            message = request.message
        )

        when (request.chatTab) {
            ChatTab.GENERAL -> broadcastAround(speaker.position, generalChatRange) { response }
            ChatTab.WHISPER -> {
                if (request.targetName != null) {
                    val addressee = gameWorld.findCharacterByName(request.targetName)
                    send { response }
                    sendTo(addressee.id) { response }
                }
            }
            ChatTab.SHOUT, ChatTab.TRADE -> {
                val closestTown = TownRegistry.findClosestByPosition(speaker.position)
                gameWorld.findAllCharacters().forEachMatching(
                    predicate = { TownRegistry.findClosestByPosition(it.position) == closestTown },
                    action = { sendTo(it.id) { response }}
                )
            }

            else -> send { SystemMessageResponse("${request.chatTab} chat is not supported yet") }
        }

    }

}
