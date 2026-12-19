package org.l2kserver.game.configuration

import com.hazelcast.config.Config
import com.hazelcast.core.Hazelcast
import com.hazelcast.core.HazelcastInstance
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile

@Configuration
@Profile("test")
class HazelcastInstanceTestConfiguration {
    private val log = KotlinLogging.logger(javaClass.name)

    @Bean(destroyMethod = "shutdown")
    fun hazelcast(): HazelcastInstance {
        val config = Config()
        config.clusterName = "L2K"

        return Hazelcast.newHazelcastInstance(config).also { log.info { "Started TEST hazelcast instance" } }
    }

}
