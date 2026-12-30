package app.pleromastisk.data

/** Én side fra tjeneren. [next] er stien til neste side, eller null når det ikke er flere. */
class Page<T>(val items: List<T>, val next: String?)

private val NextLink = Regex("""<([^>]+)>\s*;[^,<]*\brel="?next"?""", RegexOption.IGNORE_CASE)

/**
 * Stien til neste side fra en «Link»-header. Brukes der ID-en det blas etter ikke finnes i svaret
 * (dempede, blokkerte). Bare sti og parametre tas med, så innloggingen aldri sendes til en annen tjener.
 */
internal fun nextPagePath(link: String?): String? {
    val url = link?.let { NextLink.find(it) }?.groupValues?.get(1) ?: return null
    val path = if ("://" in url) "/" + url.substringAfter("://").substringAfter('/', "") else url
    return path.takeIf { it.startsWith("/api/") }
}
