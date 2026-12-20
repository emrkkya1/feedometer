package app.feedometer.core.rules

import java.net.IDN
import java.net.URI
import java.util.Locale

/** Exact host boundaries, never substring URL matching. Paths/queries are not stored. */
object Websites {
    const val PREFIX = "web:"
    val browsers = mapOf(
        "com.android.chrome" to setOf("url_bar"),
        "com.chrome.beta" to setOf("url_bar"),
        "org.mozilla.firefox" to setOf("mozac_browser_toolbar_url_view", "mozac_browser_toolbar_edit_url_view"),
        "com.sec.android.app.sbrowser" to setOf("location_bar_edit_text"),
        "com.microsoft.emmx" to setOf("url_bar"),
        "com.brave.browser" to setOf("url_bar"),
    )
    val suggestions = mapOf(
        "com.instagram.android" to "instagram.com",
        "com.google.android.youtube" to "youtube.com",
        "com.zhiliaoapp.musically" to "tiktok.com",
        "com.twitter.android" to "x.com",
        "com.facebook.katana" to "facebook.com",
        "com.reddit.frontpage" to "reddit.com",
    )
    fun host(value: String): String? = runCatching {
        val input = value.trim()
        require(input.length in 1..2048 && input.none { it.isWhitespace() })
        val uri = URI(if ("://" in input) input else "https://$input")
        require(uri.scheme.lowercase(Locale.ROOT) in setOf("https", "http") && uri.rawUserInfo == null)
        val authority = uri.rawAuthority ?: error("No domain")
        require(':' !in authority && '@' !in authority)
        val domain = IDN.toASCII(authority.trimEnd('.'), IDN.USE_STD3_ASCII_RULES).lowercase(Locale.ROOT)
        require(domain.length <= 253 && '.' in domain && domain.split('.').all { it.length in 1..63 } && !domain.all { it.isDigit() || it == '.' })
        domain.removePrefix("www.")
    }.getOrNull()
    fun matches(host: String, domain: String) = host == domain || host.endsWith(".$domain")
    fun domain(packageName: String) = packageName.removePrefix(PREFIX)
}
