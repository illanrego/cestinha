package br.com.cestinha.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

const val REPO_URL = "https://github.com/illanrego/cestinha"
const val ISSUES_URL = "https://github.com/illanrego/cestinha/issues"
const val RELEASES_API_URL = "https://api.github.com/repos/illanrego/cestinha/releases/latest"
const val RELEASES_PAGE_URL = "https://github.com/illanrego/cestinha/releases/latest"
const val RELEASES_APK_URL = "https://github.com/illanrego/cestinha/releases/latest/download/cestinha.apk"

data class LatestRelease(
    val tag: String,
    val version: String,
    val pageUrl: String,
    val apkUrl: String,
)

private val updateJson = Json { ignoreUnknownKeys = true; isLenient = true }

/** "v0.1.7" → "0.1.7"; pre-release/build suffixes are dropped for comparison and display. */
fun normalizeVersion(text: String): String =
    text.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')

/** Numeric dotted comparison: 0.1.10 > 0.1.9. Non-numeric versions fall back to string compare. */
fun isNewerVersion(latest: String, current: String): Boolean {
    val a = normalizeVersion(latest).split('.').map { it.toIntOrNull() }
    val b = normalizeVersion(current).split('.').map { it.toIntOrNull() }
    if (a.isNotEmpty() && b.isNotEmpty() && a.all { it != null } && b.all { it != null }) {
        for (index in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrNull(index) ?: 0
            val right = b.getOrNull(index) ?: 0
            if (left!! != right!!) return left > right
        }
        return false
    }
    return normalizeVersion(latest) > normalizeVersion(current)
}

/** Parses GitHub's "latest release" JSON; null when there is no usable tag. */
fun parseLatestRelease(body: String): LatestRelease? {
    val root = runCatching { updateJson.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
    val tag = root["tag_name"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val page = root["html_url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("https://") } ?: RELEASES_PAGE_URL
    val apk = (root["assets"] as? JsonArray)
        ?.mapNotNull { it as? JsonObject }
        ?.firstOrNull { it["name"]?.jsonPrimitive?.contentOrNull == "cestinha.apk" }
        ?.get("browser_download_url")?.jsonPrimitive?.contentOrNull
        ?.takeIf { it.startsWith("https://") }
        ?: RELEASES_APK_URL
    return LatestRelease(tag, normalizeVersion(tag), page, apk)
}

class UpdateChecker(
    private val client: OkHttpClient,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Null on any failure (offline, rate limit, GitHub hiccup); the About screen offers a retry. */
    suspend fun check(): LatestRelease? = withContext(dispatcher) {
        try {
            val request = Request.Builder()
                .url(RELEASES_API_URL)
                .header("User-Agent", "Cestinha-Android")
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                parseLatestRelease(body)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            null
        }
    }
}
