package id.siberllm.mobile

import java.io.File

enum class Fit(val label: String) { OK("Bisa dijalankan"), TIGHT("Mepet"), NO("Tidak disarankan") }

data class Estimate(val fit: Fit, val need: Long, val maxContext: Int, val imageDimension: Long?)

internal const val DEFAULT_MAX_CONTEXT = 8192

fun modelFit(model: File, nCtx: Int, freeRam: Long, projector: File? = null): Estimate {
    val meta = readGguf(model)
    val arch = meta["general.architecture"] as? String ?: error("Arsitektur model tidak diketahui")
    fun number(key: String) = meta["$arch.$key"] as? Long
    val layers = number("block_count") ?: 32
    val heads = number("attention.head_count") ?: 32
    val kvHeads = number("attention.head_count_kv") ?: heads
    val headDim = number("attention.key_length") ?: ((number("embedding_length") ?: 4096) / heads)
    check(layers in 1..4096 && heads in 1..4096 && kvHeads in 1..4096 && headDim in 1..65536) {
        "Dimensi model GGUF tidak valid"
    }
    val maxContext = number("context_length")?.takeIf { it > 0 }?.coerceAtMost(Int.MAX_VALUE.toLong())
        ?.toInt() ?: DEFAULT_MAX_CONTEXT
    val bytesPerToken = 4 * layers * kvHeads * headDim // K+V, f16
    val imageDimension = number("embedding_length")?.takeIf { arch == "gemma3" && it == 2560L }
    val visionRam = if (projector == null) 0L else {
        val image = readGguf(projector)
        check(imageDimension != null && image["general.architecture"] == "clip" &&
            image["clip.projector_type"] == arch && image["clip.has_vision_encoder"] == true &&
            image["clip.vision.projection_dim"] == imageDimension) {
            "Proyektor tidak cocok. Pilih file mmproj untuk Gemma 3 4B."
        }
        // Cadangan untuk buffer vision dan tensor yang dikemas ulang pada CPU ARM64.
        projector.length() + 2048L * 1024 * 1024
    }
    val base = model.length() + 300L * 1024 * 1024 + visionRam
    val tokens = minOf(nCtx, maxContext).toLong().coerceAtMost((Long.MAX_VALUE - base) / bytesPerToken)
    val need = base + tokens * bytesPerToken
    val fit = when {
        need <= freeRam * 8 / 10 -> Fit.OK
        need <= freeRam -> Fit.TIGHT
        else -> Fit.NO
    }
    return Estimate(fit, need, maxContext, imageDimension)
}
