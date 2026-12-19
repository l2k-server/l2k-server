package org.l2kserver.game.service

import io.github.oshai.kotlinlogging.KotlinLogging
import org.l2kserver.game.utils.PluginLoader
import org.springframework.boot.context.event.ApplicationStartedEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Service

/**
 * Service to load and handle plugins
 */
@Service
class PluginService(
    private val pluginLoader: PluginLoader
) {

    private val log = KotlinLogging.logger(javaClass.name)

    @EventListener(ApplicationStartedEvent::class)
    fun invokePlugins() {
        log.debug { "Start launching plugins" }
        pluginLoader.plugins.forEach {
            it.invoke()
        }

        log.info { "Applied ${pluginLoader.plugins.size} plugins" }
    }
}
