package app.pleromastisk.data

/**
 * Hvor den som leser er i startfeeden: [reading] er innlegget øverst på skjermen, og [newest] det
 * nyeste innlegget som har vært vist. Lagres per bruker, så feeden åpner der man slapp.
 */
class FeedPosition(private val store: SessionStore, private val accountKey: String) {
    var reading: String? = null
        private set
    var newest: String? = null
        private set

    init {
        val saved = store.homePosition(accountKey)
        reading = saved?.first
        newest = saved?.second
    }

    /** Innlegget [id] ligger nå øverst på skjermen. */
    fun at(id: String) {
        val top = newest?.takeIf { compareIds(it, id) > 0 } ?: id
        if (id == reading && top == newest) return
        reading = id
        newest = top
        store.setHomePosition(accountKey, id, top)
    }
}

/** Plassen til innlegget man leste, eller til det neste eldre hvis det er slettet. Null når listen ikke når så langt. */
internal fun resumeIndex(ids: List<String>, reading: String): Int? =
    ids.indexOfFirst { compareIds(it, reading) <= 0 }.takeIf { it >= 0 }

/** Hvor mange innlegg øverst som er nyere enn det nyeste man har sett. */
internal fun unseenCount(ids: List<String>, newest: String?): Int =
    if (newest == null) 0 else ids.takeWhile { compareIds(it, newest) > 0 }.size
