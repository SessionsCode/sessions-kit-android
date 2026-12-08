package website.sessions.core.graphql

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AcceptLanguageInterceptorTest {
    @Test
    fun theDevicesFirstLanguageLeadsWithFallingQValues() {
        assertEquals("fr-CA,en-US;q=0.9", AcceptLanguageInterceptor.headerValue(listOf("fr-CA", "en-US")))
        assertEquals("es-MX", AcceptLanguageInterceptor.headerValue(listOf("es-MX")))
    }

    @Test
    fun theFirstLanguageTheAppSpeaksGoesFirst() {
        // Android draws the app in French here, so the server answers in French too.
        assertEquals("fr-FR,de-DE;q=0.9,en-GB;q=0.8", AcceptLanguageInterceptor.headerValue(listOf("de-DE", "fr-FR", "en-GB")))
    }

    @Test
    fun noLanguageTheAppSpeaksKeepsTheDevicesOrder() {
        assertEquals("de-DE,ja-JP;q=0.9", AcceptLanguageInterceptor.headerValue(listOf("de-DE", "ja-JP")))
    }

    @Test
    fun emptyOrUndeterminedListsSendNothing() {
        assertNull(AcceptLanguageInterceptor.headerValue(emptyList()))
        assertNull(AcceptLanguageInterceptor.headerValue(listOf("", "und")))
    }

    @Test
    fun longListsStopAtNineTags() {
        val tags = (1..12).map { "x$it" } + "en"
        val value = AcceptLanguageInterceptor.headerValue(tags)!!
        assertEquals(9, value.split(',').size)
        assertEquals("en", value.split(',').first())
        assertEquals("x8;q=0.2", value.split(',').last())
    }

    @Test
    fun everyRequestCarriesTheHeader() {
        val sent = send(Request.Builder().url("https://go.sessions.website/api/graphql").build(), listOf("es-US", "en-US"))
        assertEquals("es-US,en-US;q=0.9", sent.header("Accept-Language"))
    }

    @Test
    fun aRequestsOwnHeaderIsKept() {
        val request = Request.Builder().url("https://go.sessions.website/api/graphql").header("Accept-Language", "en").build()
        assertEquals("en", send(request, listOf("fr-CA")).header("Accept-Language"))
    }

    /** The request as it leaves the client, answered in memory. */
    private fun send(request: Request, languages: List<String>): Request {
        var seen: Request? = null
        val client = OkHttpClient.Builder()
            .addInterceptor(AcceptLanguageInterceptor { languages })
            .addInterceptor(
                Interceptor { chain ->
                    seen = chain.request()
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(204)
                        .message("No Content")
                        .body("".toResponseBody())
                        .build()
                },
            )
            .build()
        client.newCall(request).execute().close()
        return seen!!
    }
}
