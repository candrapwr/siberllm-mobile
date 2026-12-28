package id.siberllm.mobile

import java.io.File

suspend fun benchmark(server: LlamaServerProcess, model: File, nCtx: Int, report: (String) -> Unit) {
    for (threads in listOf(2, 4, 6).filter { it <= Runtime.getRuntime().availableProcessors() }) {
        server.start(model, threads, nCtx)
        val (_, speed) = server.ask("Jelaskan apa itu hujan dalam beberapa kalimat.")
        report("$threads thread: %.1f token/detik".format(speed))
    }
    server.stop()
}
