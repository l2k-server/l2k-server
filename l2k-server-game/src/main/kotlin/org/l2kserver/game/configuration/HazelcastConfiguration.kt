package org.l2kserver.game.configuration

import com.hazelcast.client.HazelcastClient
import com.hazelcast.client.config.ClientConfig
import com.hazelcast.core.HazelcastInstance
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile

@Configuration
@Profile("!test")
class HazelcastConfiguration(
    @param:Value($$"${server.name}") private val serverName: String
) {
    private val log = KotlinLogging.logger(javaClass.name)

    @Bean
    fun hazelcast(): HazelcastInstance {
        val config = ClientConfig()
        config.instanceName = serverName
        config.clusterName = "L2K"

        return HazelcastClient.newHazelcastClient(config).also { log.info { "Started GameServer hazelcast client" } }
    }

}
