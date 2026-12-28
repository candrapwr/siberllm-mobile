package id.siberllm.mobile.server

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

data class Entry(val time: Long, val route: String, val status: Int, val duration: Long)
data class Statistics(
    val requests: Int = 0,
    val errors: Int = 0,
    val active: Int = 0,
    val speed: Double = 0.0,
    val log: List<Entry> = emptyList()
)

class ServerStats {
    val values = MutableStateFlow(Statistics())

    fun begin(): Long {
        values.update { it.copy(active = it.active + 1) }
        return SystemClock.elapsedRealtime()
    }

    fun finish(route: String, code: Int, started: Long, speed: Double = 0.0) {
        val event = Entry(System.currentTimeMillis(), route, code, SystemClock.elapsedRealtime() - started)
        values.update { old ->
            old.copy(
                requests = old.requests + 1,
                errors = old.errors + if (code >= 400) 1 else 0,
                active = (old.active - 1).coerceAtLeast(0),
                speed = if (speed.isFinite() && speed > 0) speed else old.speed,
                log = (listOf(event) + old.log).take(100)
            )
        }
    }
}
