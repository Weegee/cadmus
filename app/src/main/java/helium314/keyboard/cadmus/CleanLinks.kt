// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

/** Removes from links what only tells the receiver's website where the link came from. */
object CleanLinks {
    private val link = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private const val SENTENCE_END = ".,;:!?)]}'"
    private val trackers = setOf(
        "fbclid", "gclid", "gclsrc", "dclid", "gbraid", "wbraid", "msclkid", "yclid", "twclid", "ttclid", "li_fat_id",
        "igsh", "igshid", "mc_cid", "mc_eid", "mkt_tok", "_hsenc", "_hsmi", "__hssc", "__hstc", "__hsfp", "hsctatracking",
        "vero_id", "vero_conv", "oly_anon_id", "oly_enc_id", "wt_mc", "wt_zmc", "ml_subscriber", "ml_subscriber_hash",
        "s_cid", "_openstat", "rb_clickid", "srsltid",
    )
    private val trackerPrefixes = listOf("utm_", "mtm_", "pk_", "piwik_", "matomo_")
    /** "si" says who shared, but only on these sites. Elsewhere it may be needed. */
    private val sharerIdHosts = listOf("youtube.com", "youtu.be", "spotify.com")

    @JvmStatic
    fun clean(text: String): String = if (!text.contains("://") || !text.contains('?')) text
        else link.replace(text) { cleanLink(it.value) }

    private fun cleanLink(linkAndEnd: String): String {
        val url = linkAndEnd.trimEnd { it in SENTENCE_END }
        val end = linkAndEnd.substring(url.length)
        val fragmentAt = url.indexOf('#').takeIf { it >= 0 } ?: url.length
        val queryAt = url.indexOf('?')
        if (queryAt !in 0 until fragmentAt) return linkAndEnd
        val host = url.substringAfter("://").substringBefore('?').substringBefore('/').substringBefore(':').lowercase()
        val parameters = url.substring(queryAt + 1, fragmentAt).split('&')
        val kept = parameters.filterNot { isTracker(it.substringBefore('=').lowercase(), host) }
        if (kept.size == parameters.size) return linkAndEnd
        val query = if (kept.isEmpty()) "" else kept.joinToString("&", "?")
        return url.substring(0, queryAt) + query + url.substring(fragmentAt) + end
    }

    private fun isTracker(name: String, host: String) = name in trackers || trackerPrefixes.any { name.startsWith(it) }
        || name == "si" && sharerIdHosts.any { host == it || host.endsWith(".$it") }
}
