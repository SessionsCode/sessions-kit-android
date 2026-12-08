package website.sessions.core.graphql

import android.os.LocaleList
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Sends the app's language as `Accept-Language` on every request, so a
 * signed-out visitor's server messages (a refused sign-up, a validation error)
 * come back in the language the app shows rather than English. A signed-in
 * person's `users.locale` still wins on the server.
 *
 * The counterpart to iOS, whose URLSession sends the app's resolved language
 * itself. Android sends nothing, so add this to each app's shared
 * [okhttp3.OkHttpClient]. The device's languages are read on every request, so
 * a change in Settings applies without a restart. A request that already
 * carries `Accept-Language` keeps it.
 */
class AcceptLanguageInterceptor(
    private val preferredLanguageTags: () -> List<String> = ::deviceLanguageTags,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.header(HEADER) != null) return chain.proceed(request)
        val value = headerValue(preferredLanguageTags()) ?: return chain.proceed(request)
        return chain.proceed(request.newBuilder().header(HEADER, value).build())
    }

    companion object {
        const val HEADER = "Accept-Language"

        /**
         * The languages the apps are translated into (`res/values` is English,
         * plus `values-fr` and `values-es`) — the server's
         * `SUPPORTED_CONTENT_LOCALES` too.
         */
        val APP_LANGUAGES = listOf("en", "fr", "es")

        /**
         * `fr-CA,en-US;q=0.9` from the device's preferred languages, most
         * preferred first. The server reads only the first tag, so the first
         * language the app is translated into goes first: the one Android
         * draws the app's own strings in. A device set to German then French
         * shows the app in French and asks the server for French too. The
         * rest follow in order with falling q-values; `null` when there are no
         * usable tags.
         */
        fun headerValue(preferred: List<String>): String? {
            val tags = preferred.map { it.trim() }.filter { it.isNotEmpty() && it != "und" }.distinct()
            if (tags.isEmpty()) return null
            val app = tags.firstOrNull { it.substringBefore('-').lowercase() in APP_LANGUAGES }
            val ordered = if (app == null) tags else listOf(app) + (tags - app)
            return ordered.take(MAX_TAGS).mapIndexed { index, tag ->
                if (index == 0) tag else "$tag;q=0.${10 - index}"
            }.joinToString(",")
        }

        /** Enough for any real preference list, and keeps q-values one digit. */
        private const val MAX_TAGS = 9

        private fun deviceLanguageTags(): List<String> = LocaleList.getDefault().toLanguageTags().split(',')
    }
}
