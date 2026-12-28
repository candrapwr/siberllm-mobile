package id.siberllm.mobile.data

import android.content.Context
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import java.io.IOException
import java.util.concurrent.TimeUnit

data class Repository(val id: String, val revision: String, val gated: Boolean)
data class HubFile(@androidx.room.Embedded val repo: Repository, val path: String, val size: Long, val checksum: String) {
    val name get() = path.substringAfterLast('/')
    val verified get() = checksum.matches(Regex("[a-fA-F0-9]{64}"))
}

class Hub(context: Context) {
    private val token = HubToken(context)
    private val base = "https://huggingface.co".toHttpUrl()
    private val client = OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS).build()

    private fun request(url: HttpUrl): Request.Builder {
        require(url.host == base.host && url.isHttps)
        return Request.Builder().url(url).apply {
            token.read()?.let { header("Authorization", "Bearer $it") }
        }
    }

    private fun fetch(url: HttpUrl): JSONArray {
        client.newCall(request(url).build()).execute().use { response ->
            requireSuccess(response)
            return JSONArray(response.body!!.string())
        }
    }

    fun search(query: String): List<Repository> {
        val url = base.newBuilder().addPathSegments("api/models")
            .addQueryParameter("filter", "gguf")
            .addQueryParameter("search", query.trim().replace(Regex("\\s+"), "-"))
            .addQueryParameter("sort", "downloads").addQueryParameter("direction", "-1")
            .addQueryParameter("limit", "50")
            .addQueryParameter("expand[]", "sha").addQueryParameter("expand[]", "gated")
            .addQueryParameter("expand[]", "downloads").build()
        val results = fetch(url)
        return (0 until results.length()).mapNotNull { i ->
            val item = results.getJSONObject(i)
            val sha = item.optString("sha")
            if (sha.isBlank()) null else Repository(item.getString("id"), sha, item.optString("gated") in listOf("auto", "manual", "true"))
        }
    }

    fun files(repo: Repository): List<HubFile> {
        val url = base.newBuilder().addPathSegments("api/models").addPathSegments(repo.id)
            .addPathSegment("tree").addPathSegment(repo.revision).addQueryParameter("recursive", "true").build()
        val results = fetch(url)
        return (0 until results.length()).mapNotNull { i ->
            val item = results.getJSONObject(i)
            val path = item.getString("path")
            if (!path.endsWith(".gguf", true) || path.substringAfterLast('/').startsWith("mmproj", true) ||
                path.contains(Regex("-\\d{5}-of-\\d{5}"))) return@mapNotNull null
            val hash = item.optJSONObject("lfs")?.optString("oid").orEmpty()
            HubFile(repo, path, item.optLong("size"), hash)
        }.sortedBy { it.size }
    }

    fun download(file: HubFile, offset: Long): Call {
        val url = base.newBuilder().addPathSegments(file.repo.id).addPathSegment("resolve")
            .addPathSegment(file.repo.revision).addPathSegments(file.path).build()
        val request = request(url).header("Accept-Encoding", "identity")
        if (offset > 0) request.header("Range", "bytes=$offset-")
        return client.newCall(request.build())
    }
}

fun requireSuccess(response: Response) {
    check(response.isSuccessful) {
        when (response.code) {
            401, 403 -> "Akses ditolak. Periksa izin model dan token Hugging Face di Pengaturan."
            429 -> "Terlalu banyak permintaan. Coba lagi nanti."
            404 -> "File tidak ditemukan. Cari ulang model."
            else -> "Hugging Face tidak dapat membuka file (HTTP ${response.code}). Coba lagi."
        }
    }
}
