package id.siberllm.mobile.server

import fi.iki.elonen.NanoHTTPD
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

internal class ConnectionLimiter(
    capacity: Int,
    private val requestTimeoutMillis: Long = 15_000,
    private val connectionTimeoutMillis: Long = 360_000
) : NanoHTTPD.AsyncRunner {
    private val workers = ThreadPoolExecutor(capacity, capacity, 0, TimeUnit.MILLISECONDS, SynchronousQueue()) {
        Thread(it, "siberllm-http").apply { isDaemon = true }
    }
    private val timer = ScheduledThreadPoolExecutor(1) {
        Thread(it, "siberllm-http-timeout").apply { isDaemon = true }
    }.apply { removeOnCancelPolicy = true }
    private val active = ConcurrentHashMap.newKeySet<NanoHTTPD.ClientHandler>()
    private val requestDeadline = ThreadLocal<ScheduledFuture<*>>()

    @Synchronized
    override fun exec(handler: NanoHTTPD.ClientHandler) {
        if (workers.isShutdown) {
            handler.close()
            return
        }
        val deadline = timer.schedule(handler::close, requestTimeoutMillis, TimeUnit.MILLISECONDS)
        val lifetime = timer.schedule(handler::close, connectionTimeoutMillis, TimeUnit.MILLISECONDS)
        active.add(handler)
        try {
            workers.execute {
                requestDeadline.set(deadline)
                try {
                    handler.run()
                } finally {
                    deadline.cancel(false)
                    lifetime.cancel(false)
                    requestDeadline.remove()
                    active.remove(handler)
                }
            }
        } catch (_: RejectedExecutionException) {
            deadline.cancel(false)
            lifetime.cancel(false)
            active.remove(handler)
            handler.close()
        }
    }

    fun requestRead() {
        requestDeadline.get()?.cancel(false)
    }

    override fun closed(handler: NanoHTTPD.ClientHandler) = Unit

    @Synchronized
    override fun closeAll() {
        workers.shutdown()
        active.forEach { it.close() }
        timer.shutdownNow()
    }
}
