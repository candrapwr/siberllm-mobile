package id.siberllm.mobile.server

import com.ngrok.Forwarder
import com.ngrok.Http
import com.ngrok.Session
import java.net.URL
import java.time.Duration

internal class NgrokTunnel {
    private var session: Session? = null
    private var forwarder: Forwarder.Endpoint? = null

    fun open(token: String): String {
        val connection = Session.withAuthtoken(token)
            .heartbeatInterval(Duration.ofSeconds(15))
            .heartbeatTolerance(Duration.ofSeconds(10))
            .reconnectMaxAttempts(3)
            .connect()
        session = connection
        val endpoint = connection.httpEndpoint().scheme(Http.Scheme.HTTPS)
            .forward(URL("http://127.0.0.1:8080"))
        forwarder = endpoint
        val url = endpoint.url.trimEnd('/')
        check(url.startsWith("https://")) { "ngrok tidak memberikan alamat HTTPS." }
        return "$url/v1"
    }

    fun waitForDisconnect() {
        forwarder?.join()
    }

    fun close() {
        runCatching { forwarder?.close() }
        runCatching { session?.close() }
        forwarder = null
        session = null
    }
}
