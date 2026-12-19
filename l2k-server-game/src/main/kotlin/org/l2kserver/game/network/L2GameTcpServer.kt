package org.l2kserver.game.network

import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.aSocket
import io.ktor.network.sockets.openReadChannel
import io.ktor.network.sockets.openWriteChannel
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.bits.reverseByteOrder
import io.ktor.utils.io.readShort
import io.ktor.utils.io.writeFully
import io.ktor.utils.io.writeShort
import jakarta.annotation.PostConstruct
import jakarta.annotation.PreDestroy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.network.sockets.Socket
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.joinAll
import org.l2kserver.game.network.session.SessionContext
import org.l2kserver.game.extensions.readBytes
import org.l2kserver.game.handler.L2GameRequestHandler
import org.l2kserver.game.handler.dto.response.ResponsePacket
import org.l2kserver.game.security.GameCrypt
import org.l2kserver.game.utils.CyclicIdGenerator
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.util.concurrent.Executors
import kotlinx.coroutines.slf4j.MDCContext
import kotlinx.coroutines.withContext
import org.l2kserver.game.handler.dto.request.RequestPacket
import org.l2kserver.game.network.session.sessionContext
import org.slf4j.MDC
import java.io.EOFException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds

private const val MIN_PACKET_SIZE = 3
private const val MAX_PACKET_SIZE = 65535

@Component
class L2GameTcpServer(
    private val l2GameRequestHandler: L2GameRequestHandler,

    @param:Value($$"${server.port}") private val port: Int,
    @param:Value($$"${server.readTimeout}") private val readTimeout: Long
) {

    private val log = KotlinLogging.logger(javaClass.name)

    private val selectorManager = SelectorManager(Dispatchers.IO)
    private val executorDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val executor = CoroutineScope(executorDispatcher)

    private val idGenerator = CyclicIdGenerator()

    @PostConstruct
    fun start() = executor.launch { startListening() }

    private suspend fun startListening() = aSocket(selectorManager).tcp().bind(port = port).use { serverSocket ->
        log.info { "Server is listening on port $port" }

        while (currentCoroutineContext().isActive) {
            val socket = serverSocket.accept()
            val remoteAddress = socket.remoteAddress.toString()
            log.info { "Got connection $remoteAddress" }

            val readChannel = socket.openReadChannel()
            val sendChannel = socket.openWriteChannel(autoFlush = true)

            val gameCrypt = GameCrypt()
            val sessionId = idGenerator.next()
            val connectionScope = connectionScope(sessionId, remoteAddress)

            val sendingJob = connectionScope.launchSendingJob(gameCrypt, sendChannel)
            val readerJob = connectionScope.launchReaderJob(gameCrypt, readChannel)

            sendingJob.invokeOnCompletion { cause ->
                if (cause != null && cause !is CancellationException)
                    log.warn(cause) { "Sending job failed, closing connection" }
                readerJob.cancel()
            }

            readerJob.invokeOnCompletion { cause ->
                if (cause != null && cause !is CancellationException && cause !is EOFException)
                    log.error(cause) { "Reading job failed, closing connection" }
                sendingJob.cancel()
            }

            connectionScope.launch {
                try {
                    joinAll(readerJob, sendingJob)
                } finally {
                    cleanupConnection(connectionScope, socket)
                }
            }
        }

        log.info { "GameServer executor is cancelled" }
    }

    @PreDestroy
    fun stop() {
        executor.cancel("The server is stopped")
        executorDispatcher.close()
        selectorManager.close()

        log.info { "The server is stopped" }
    }

    private suspend fun cleanupConnection(
        connectionScope: CoroutineScope, socket: Socket
    ) = withContext(NonCancellable) {
        log.info { "Disconnected ${socket.remoteAddress}" }

        l2GameRequestHandler.handleDisconnect()
        socket.cancel()
        connectionScope.cancel()
    }

    private fun CoroutineScope.launchSendingJob(gameCrypt: GameCrypt, sendChannel: ByteWriteChannel) = launch {
        val context = sessionContext()
        log.debug { "Started response sending job for session ${context.sessionId}" }

        for (responsePacket in context.responseChannel) withMDCContext {
            log.trace { "Sending response '$responsePacket'" }
            val responseData = gameCrypt.encrypt(responsePacket.data)

            //L2 uses LittleEndian byte order
            sendChannel.writeShort((responseData.size + ResponsePacket.HEADER_SIZE).toShort().reverseByteOrder())
            sendChannel.writeFully(responseData)
        }
    }

    private fun CoroutineScope.launchReaderJob(gameCrypt: GameCrypt, readChannel: ByteReadChannel) = launch {
        while (coroutineContext.isActive) withMDCContext {
            //L2 uses LittleEndian byte order
            val dataSize = readChannel.readShort().reverseByteOrder().toUShort().toInt()

            if (dataSize !in MIN_PACKET_SIZE..MAX_PACKET_SIZE) {
                log.warn { "Client tries to send too huge packet" }
                cancel()
            }

            val data = withTimeout(readTimeout.milliseconds) {
                readChannel.readBytes(dataSize - Short.SIZE_BYTES)
            }

            val request = runCatching { RequestPacket.fromBytes(gameCrypt.decrypt(data)) }
                .onFailure { log.error(it) { "An error occurred on decoding request" } }
                .getOrNull()

            log.trace { "Got request $request" }
            l2GameRequestHandler.handleAsync(gameCrypt.initialKey, request)
        }
    }
}

private suspend inline fun <T> withMDCContext(noinline action: suspend CoroutineScope.() -> T): T {
    sessionContext().remoteAddress.let { MDC.put("remote", "[${it}] ") }
    sessionContext().getAccountNameOrNull()?.let { MDC.put("account", "[${it}] ") }
    return withContext(MDCContext(), action)
}

private fun connectionScope(sessionId: Int, remoteAddress: String) = CoroutineScope(
    SupervisorJob() + Dispatchers.IO + SessionContext(sessionId, remoteAddress)
)
