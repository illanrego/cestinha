package br.com.cestinha.data

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class EspnNbaSourceC3Test {
    @Test fun `season fetch builds one parseable envelope from all three type calls`() = runBlocking {
        val calls = mutableListOf<String>()
        val source = source { type -> calls += type; fixture("season_type$type.json") }
        val result = source.season(2027)
        assertEquals(listOf("2", "5", "3"), calls)
        assertEquals(Origin.NETWORK, result.origin)
        assertTrue(result.rawBody!!.contains("\"regular\""))
        assertEquals("2027-04-17T07:00:00Z", result.data.playoffsStart.toString())
    }

    @Test fun `failure on second season type fails the whole request`() = runBlocking {
        val source = source { type -> if (type == "5") throw IOException("play-in failed") else fixture("season_type$type.json") }
        assertTrue(runCatching { source.season(2027) }.exceptionOrNull() is IOException)
    }

    @Test fun `failure on third season type fails the whole request`() = runBlocking {
        val source = source { type -> if (type == "3") throw IOException("playoffs failed") else fixture("season_type$type.json") }
        assertTrue(runCatching { source.season(2027) }.exceptionOrNull() is IOException)
    }

    private fun source(body: (String) -> String): EspnNbaSource {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val type = chain.request().url.pathSegments.last()
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body(type).toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        return EspnNbaSource(client, nowEpochMs = { 99L })
    }

    private fun fixture(name: String) = checkNotNull(javaClass.classLoader?.getResource("fixtures/$name")).readText()
}
