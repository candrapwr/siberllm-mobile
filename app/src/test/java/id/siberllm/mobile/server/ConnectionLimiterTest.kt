package id.siberllm.mobile.server

import fi.iki.elonen.NanoHTTPD
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionLimiterTest {
    @Test fun closesExcessConnectionsBeforeServingThemAndReusesCapacity() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val server = object : NanoHTTPD("127.0.0.1", 0) {
            override fun serve(session: IHTTPSession): Response {
                entered.countDown()
                check(release.await(5, TimeUnit.SECONDS))
                return newFixedLengthResponse("ok").apply { closeConnection(true) }
            }
        }
        server.setAsyncRunner(ConnectionLimiter(capacity = 1))
        server.start(1000)
        fun request() = Socket("127.0.0.1", server.listeningPort).apply {
            soTimeout = 1500
            getOutputStream().write("GET / HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n".toByteArray())
        }
        try {
            request().use { accepted ->
                assertTrue(entered.await(2, TimeUnit.SECONDS))
                request().use { rejected ->
                    val result = try {
                        rejected.getInputStream().read()
                    } catch (_: SocketException) {
                        -1
                    }
                    assertEquals(-1, result)
                }
                release.countDown()
                assertTrue(accepted.getInputStream().bufferedReader().readText().endsWith("ok"))
            }
            // The socket can reach EOF just before the worker returns to the pool.
            val reuse = (1..10).any {
                Thread.sleep(25)
                request().use { socket ->
                    try { socket.getInputStream().bufferedReader().readText().endsWith("ok") }
                    catch (_: SocketException) { false }
                }
            }
            assertTrue(reuse)
        } finally {
            release.countDown()
            server.stop()
        }
    }
}
