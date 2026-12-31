package app.pleromastisk.vm

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pleromastisk.Graph
import app.pleromastisk.R
import app.pleromastisk.data.Account
import app.pleromastisk.data.FeedPosition
import app.pleromastisk.data.MastoList
import app.pleromastisk.data.Notification
import app.pleromastisk.data.Page
import app.pleromastisk.data.Poll
import app.pleromastisk.data.Relationship
import app.pleromastisk.data.Status
import app.pleromastisk.data.TimelineKind
import app.pleromastisk.data.compareIds
import app.pleromastisk.data.resumeIndex
import app.pleromastisk.data.unseenCount
import app.pleromastisk.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Felles håndtering av favoritt/del/bokmerke/avstemning/sletting for alle lister med innlegg. */
abstract class StatusListViewModel : ViewModel() {
    protected val _items = MutableStateFlow<List<Status>>(emptyList())
    val items: StateFlow<List<Status>> = _items.asStateFlow()

    init {
        viewModelScope.launch { Graph.accountHidden.collect(::onAccountHidden) }
    }

    /** Kontoen ble dempet eller blokkert: fjern det den har skrevet eller delt. */
    protected open fun onAccountHidden(id: String) {
        _items.update { list -> list.filterNot { it.account.id == id || it.reblog?.account?.id == id } }
    }

    protected fun launchAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Graph.toast(e.userMessage())
            }
        }
    }

    /** [updated] kan være en «wrapper» rundt et delt innlegg – da er det `reblog` som er originalen. */
    private fun replaceStatus(updated: Status) {
        val orig = updated.reblog ?: updated
        _items.update { list ->
            list.map { s ->
                when {
                    s.reblog?.id == orig.id -> s.copy(reblog = orig)
                    s.id == orig.id -> orig
                    else -> s
                }
            }
        }
    }

    fun toggleFavourite(s: Status) = launchAction { replaceStatus(Graph.api.favourite(s.id, !s.favourited)) }
    fun toggleBoost(s: Status) = launchAction { replaceStatus(Graph.api.reblog(s.id, !s.reblogged)) }
    fun toggleBookmark(s: Status) = launchAction { replaceStatus(Graph.api.bookmark(s.id, !s.bookmarked)) }
    fun togglePin(s: Status) = launchAction {
        replaceStatus(Graph.api.pin(s.id, !s.pinned))
        Graph.toast(Graph.str(if (s.pinned) R.string.unpinned else R.string.pinned))
    }

    fun vote(owner: Status, poll: Poll, choices: List<Int>) = launchAction {
        val updated = Graph.api.vote(poll.id, choices)
        _items.update { list ->
            list.map { x ->
                val inner = x.reblog ?: x
                when {
                    inner.id != owner.id -> x
                    x.reblog != null -> x.copy(reblog = inner.copy(poll = updated))
                    else -> inner.copy(poll = updated)
                }
            }
        }
    }

    fun delete(s: Status) = launchAction {
        Graph.api.deleteStatus(s.id)
        _items.update { list -> list.filterNot { it.id == s.id || it.reblog?.id == s.id } }
    }
}

data class Paging(
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val endReached: Boolean = false,
    val error: String? = null,
)

/** Liste med «hent flere»-paginering (max_id) og pull-to-refresh. */
abstract class PagedStatusViewModel(
    /** Satt for startfeeden: den åpner der man slapp, og beholder plassen når den lastes på nytt. */
    private val position: FeedPosition? = null,
) : StatusListViewModel() {
    val resumes: Boolean get() = position != null

    /** Innlegget listen skal rulle til etter første lasting. Nullstilles med [resumed]. */
    private val _resumeAt = MutableStateFlow<String?>(null)
    val resumeAt: StateFlow<String?> = _resumeAt.asStateFlow()

    /** Antall innlegg øverst som er kommet siden sist. */
    private val _unseen = MutableStateFlow(0)
    val unseen: StateFlow<Int> = _unseen.asStateFlow()
    private var refreshedAt = 0L

    fun resumed() {
        _resumeAt.value = null
    }

    /** Listen vises på nytt fra toppen: rull dit man var, hvis innleggene allerede er lastet. */
    fun resumeAgain() {
        val reading = position?.reading ?: return
        val ids = _items.value.map { it.id }
        _resumeAt.value = resumeIndex(ids, reading)?.takeIf { it > 0 }?.let { ids[it] }
    }

    /** Innlegget [id] ligger øverst på skjermen. */
    fun reading(id: String) {
        if (position == null || _resumeAt.value != null) return
        val list = _items.value
        if (list.none { it.id == id }) return
        position.at(id)
        _unseen.value = unseenCount(list.map { it.id }, position.newest)
    }

    /** Ser etter nye innlegg når man kommer tilbake til appen etter en stund. */
    fun refreshIfStale() {
        if (position == null || _items.value.isEmpty() || _paging.value.refreshing) return
        if (SystemClock.elapsedRealtime() - refreshedAt > STALE_MS) refresh()
    }

    /** Henter fra toppen og ned til [reading], så det ikke blir hull mellom nye innlegg og der man var. */
    private suspend fun fetchDownTo(reading: String): Pair<List<Status>, Boolean> {
        val out = mutableListOf<Status>()
        var maxId: String? = null
        // Har man rullet langt ned i det som er lastet, må det hentes minst like mye igjen
        repeat(maxOf(RESUME_PAGES, _items.value.size / 20 + 2)) {
            val page = fetch(maxId)
            if (page.isEmpty()) return out to true
            maxId = page.last().id
            cursor = maxId
            out += page.filter(::accept)
            if (compareIds(page.last().id, reading) <= 0 && out.size >= MIN_PER_LOAD) return out to false
        }
        return out to false
    }

    private val _paging = MutableStateFlow(Paging())
    val paging: StateFlow<Paging> = _paging.asStateFlow()
    private var refreshJob: Job? = null
    private var moreJob: Job? = null

    /** Siste innlegg serveren sendte (før filtrering i appen) – brukes til «hent flere». */
    private var cursor: String? = null

    protected abstract suspend fun fetch(maxId: String?): List<Status>

    /** Filter i appen. Luker det bort mye, hentes flere sider på rad (se [maxPagesPerLoad]). */
    protected open fun accept(s: Status) = true

    /** Hvor mange sider som høyst hentes på rad for å fylle opp etter [accept]. */
    protected open val maxPagesPerLoad = 1

    init {
        viewModelScope.launch { Graph.posted.collect { if (_items.value.isNotEmpty()) refresh() } }
    }

    /** Henter én eller flere sider fra [from]. Gir innleggene som slapp gjennom, og om enden er nådd. */
    private suspend fun fetchFiltered(from: String?): Pair<List<Status>, Boolean> {
        val out = mutableListOf<Status>()
        var maxId = from
        repeat(maxPagesPerLoad) {
            val page = fetch(maxId)
            if (page.isEmpty()) return out to true
            maxId = page.last().id
            cursor = maxId
            out += page.filter(::accept)
            if (out.size >= MIN_PER_LOAD) return out to false
        }
        return out to false
    }

    fun ensureLoaded() {
        if (_items.value.isEmpty() && !_paging.value.refreshing) refresh()
    }

    fun refresh() {
        refreshJob?.cancel()
        moreJob?.cancel()
        refreshJob = viewModelScope.launch {
            _paging.update { it.copy(refreshing = true, loading = false, error = null) }
            try {
                val reading = position?.reading
                val (page, end) = if (reading != null) fetchDownTo(reading) else fetchFiltered(null)
                refreshedAt = SystemClock.elapsedRealtime()
                if (position != null) {
                    val ids = page.map { it.id }
                    // Bare første gang: siden holder listen selv på innlegget som er øverst
                    if (_items.value.isEmpty() && reading != null) {
                        _resumeAt.value = resumeIndex(ids, reading)?.takeIf { it > 0 }?.let { ids[it] }
                    }
                    _unseen.value = unseenCount(ids, position.newest)
                }
                _items.value = page
                _paging.update { it.copy(refreshing = false, loading = false, endReached = end) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _paging.update { it.copy(refreshing = false, error = e.userMessage()) }
            }
        }
    }

    fun loadMore() {
        val p = _paging.value
        val from = cursor ?: return
        if (p.loading || p.refreshing || p.endReached) return
        moreJob = viewModelScope.launch {
            _paging.update { it.copy(loading = true) }
            try {
                val (page, end) = fetchFiltered(from)
                val known = _items.value.map { it.id }.toSet()
                _items.update { it + page.filter { s -> s.id !in known } }
                _paging.update { it.copy(loading = false, endReached = end) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _paging.update { it.copy(loading = false, error = e.userMessage()) }
            }
        }
    }

    private companion object {
        const val MIN_PER_LOAD = 5

        /** Hvor mange sider som høyst hentes for å finne igjen plassen. Er man lenger bak, starter feeden øverst. */
        const val RESUME_PAGES = 8

        /** Så lenge etter siste lasting (millisekunder) sees det etter nye innlegg når man kommer tilbake. */
        const val STALE_MS = 5 * 60 * 1000L
    }
}

class TimelineViewModel(
    private val kind: TimelineKind,
    position: FeedPosition? = null,
) : PagedStatusViewModel(position) {
    override suspend fun fetch(maxId: String?) = Graph.api.timeline(kind, maxId)
}

/**
 * Samme feed som i «Hjem», men bare innlegg med bilder eller video (fanen «Bilder»).
 * [source] henter én side; offentlige tidslinjer kan be tjeneren om å filtrere selv.
 */
class MediaFeedViewModel(
    position: FeedPosition? = null,
    private val source: suspend (maxId: String?) -> List<Status>,
) : PagedStatusViewModel(position) {
    override suspend fun fetch(maxId: String?) = source(maxId)
    override fun accept(s: Status) = (s.reblog ?: s).hasVisualMedia
    override val maxPagesPerLoad = 5
}

/** Pixelfeds «Discover» (trender) for [range]: daily, monthly eller yearly. Én side. */
class DiscoverViewModel(private val range: String) : PagedStatusViewModel() {
    override suspend fun fetch(maxId: String?) = if (maxId != null) emptyList() else Graph.api.pixelfedTrending(range)
    override fun accept(s: Status) = (s.reblog ?: s).hasVisualMedia
}

/** Én emneknagg. [onlyMedia] (Pixelfed): bare innlegg med bilder eller video, som i «Bilder». */
class TagViewModel(private val tag: String, private val onlyMedia: Boolean = false) : PagedStatusViewModel() {
    override suspend fun fetch(maxId: String?) = Graph.api.tagTimeline(tag, maxId, onlyMedia)
    override fun accept(s: Status) = !onlyMedia || (s.reblog ?: s).hasVisualMedia
    override val maxPagesPerLoad get() = if (onlyMedia) 5 else 1
}

/** Den samlede emneknagg-feeden: innlegg med minst én av [tags]. */
class TagsFeedViewModel(private val tags: List<String>) : PagedStatusViewModel() {
    override suspend fun fetch(maxId: String?) = Graph.api.tagsTimeline(tags, maxId)
}

/**
 * Bokmerkene eller favorittene mine. Tjeneren sorterer etter når innlegget ble lagret, så neste side
 * må hentes med stien den oppgir ([Page.next]) og ikke med ID-en til det siste innlegget.
 */
class SavedPostsViewModel(private val source: suspend (next: String?) -> Page<Status>) : PagedStatusViewModel() {
    private var next: String? = null

    override suspend fun fetch(maxId: String?): List<Status> {
        if (maxId != null && next == null) return emptyList()
        val page = source(if (maxId == null) null else next)
        next = page.next
        return page.items.distinctBy { it.id }
    }
}

class ListTimelineViewModel(private val listId: String) : PagedStatusViewModel() {
    override suspend fun fetch(maxId: String?) = Graph.api.listTimeline(listId, maxId)
}

/** Brukerens egne lister (vises som nedtrekksmeny i toppen av «Hjem»). */
class ListsViewModel : ViewModel() {
    private val _lists = MutableStateFlow<List<MastoList>>(emptyList())
    val lists: StateFlow<List<MastoList>> = _lists.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            try {
                _lists.value = Graph.api.lists().sortedBy { it.title.lowercase() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Lister er en bonus – feil her skal ikke forstyrre resten av appen.
            }
        }
    }
}

class AccountViewModel(private val accountId: String) : PagedStatusViewModel() {
    private val _account = MutableStateFlow<Account?>(null)
    val account: StateFlow<Account?> = _account.asStateFlow()
    private val _relationship = MutableStateFlow<Relationship?>(null)
    val relationship: StateFlow<Relationship?> = _relationship.asStateFlow()

    /** «Kun media»: bare brukerens egne innlegg med bilde eller video. Alltid på for Pixelfed, som bare har bildeinnlegg. */
    private val _mediaOnly = MutableStateFlow(Graph.store.isPixelfed)
    val mediaOnly: StateFlow<Boolean> = _mediaOnly.asStateFlow()

    override suspend fun fetch(maxId: String?) = Graph.api.accountStatuses(accountId, maxId, _mediaOnly.value)

    // Lyd og delte innlegg kan slippe gjennom tjenerens filter; de lukes bort her.
    override fun accept(s: Status) = !_mediaOnly.value || (s.reblog == null && s.hasVisualMedia)

    override val maxPagesPerLoad get() = if (_mediaOnly.value) 5 else 1

    fun setMediaOnly(on: Boolean) {
        if (_mediaOnly.value == on) return
        _mediaOnly.value = on
        _items.value = emptyList()
        refresh()
    }

    fun loadHeader(isMe: Boolean) = launchAction {
        _account.value = Graph.api.account(accountId)
        if (!isMe) _relationship.value = Graph.api.relationship(accountId)
    }

    /** Profilen er redigert et annet sted: vis den nye versjonen uten å hente på nytt. */
    fun showUpdated(account: Account) {
        if (account.id == accountId && _account.value != null) _account.value = account
    }

    // Profilen skal fortsatt vise innleggene; bare knappene endres
    override fun onAccountHidden(id: String) {
        if (id == accountId) launchAction { _relationship.value = Graph.api.relationship(accountId) }
        else super.onAccountHidden(id)
    }

    fun unmute() = launchAction { _relationship.value = Graph.api.mute(accountId, false) }

    fun unblock() = launchAction {
        _relationship.value = Graph.api.block(accountId, false)
        refresh()
    }

    fun toggleFollow() = launchAction {
        val following = _relationship.value?.let { it.following || it.requested } ?: false
        _relationship.value = Graph.api.follow(accountId, !following)
        _account.value = Graph.api.account(accountId)
    }

    /** Mine lister og hvilke av dem kontoen ligger i (null til de er hentet). */
    private val _lists = MutableStateFlow<ListMembership?>(null)
    val lists: StateFlow<ListMembership?> = _lists.asStateFlow()

    fun loadLists() = launchAction {
        _lists.value = null
        coroutineScope {
            val all = async { Graph.api.lists() }
            val mine = async { Graph.api.accountLists(accountId) }
            _lists.value = ListMembership(all.await().sortedBy { it.title.lowercase() }, mine.await().map { it.id }.toSet())
        }
    }

    fun setInList(listId: String, add: Boolean) = launchAction {
        Graph.api.setInList(listId, accountId, add)
        _lists.update { m -> m?.copy(memberOf = if (add) m.memberOf + listId else m.memberOf - listId) }
    }

    fun createListAndAdd(title: String) = launchAction {
        val list = Graph.api.createList(title.trim())
        Graph.api.setInList(list.id, accountId, add = true)
        _lists.update { m ->
            m?.copy(lists = (m.lists + list).sortedBy { it.title.lowercase() }, memberOf = m.memberOf + list.id)
        }
    }
}

data class ListMembership(val lists: List<MastoList>, val memberOf: Set<String>)

class ThreadViewModel(private val id: String) : StatusListViewModel() {
    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    private var started = false

    init {
        viewModelScope.launch { Graph.posted.collect { if (started) reload() } }
    }

    // Innlegget tråden er åpnet på blir stående, så siden ikke blir tom
    override fun onAccountHidden(id: String) {
        _items.update { list -> list.filterNot { it.account.id == id && it.id != this.id } }
    }

    fun load() {
        if (started) return
        started = true
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            try {
                coroutineScope {
                    val st = async { Graph.api.status(id) }
                    val ctx = async { Graph.api.statusContext(id) }
                    val context = ctx.await()
                    _items.value = context.ancestors + st.await() + context.descendants
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                started = false
                _error.value = e.userMessage()
            } finally {
                _loading.value = false
            }
        }
    }
}

enum class NotificationFilter { ALL, REPLIES }

/** Høyst så mange sider (à 40) med følgeforespørsler hentes. */
private const val MAX_REQUEST_PAGES = 5

class NotificationsViewModel : ViewModel() {
    /** Brukeren varslene gjelder. «Sett» lagres på den, også om man bytter bruker mens siden lukkes. */
    private val accountKey = Graph.store.activeKey

    private val _items = MutableStateFlow<List<Notification>>(emptyList())
    val items: StateFlow<List<Notification>> = _items.asStateFlow()
    private val _paging = MutableStateFlow(Paging())
    val paging: StateFlow<Paging> = _paging.asStateFlow()
    /** Følgeforespørsler som venter på svar, og ID-ene til dem som besvares akkurat nå. */
    private val _requests = MutableStateFlow<List<Account>>(emptyList())
    val requests: StateFlow<List<Account>> = _requests.asStateFlow()
    private val _answering = MutableStateFlow<Set<String>>(emptySet())
    val answering: StateFlow<Set<String>> = _answering.asStateFlow()
    private var requestsJob: Job? = null

    private val _filter = MutableStateFlow(NotificationFilter.ALL)
    val filter: StateFlow<NotificationFilter> = _filter.asStateFlow()

    /**
     * Varsler som er nyere enn det øverste brukeren hadde sett sist hen forlot varselsiden.
     * Telles ved hver lasting/oppdatering (også første gang), så varsler som kom mens man var
     * et annet sted – eller mens appen var lukket – kommer med.
     */
    private val _newCount = MutableStateFlow(0)
    val newCount: StateFlow<Int> = _newCount.asStateFlow()

    init {
        viewModelScope.launch {
            Graph.accountHidden.collect { id ->
                _items.update { list -> list.filterNot { it.account.id == id || it.status?.account?.id == id } }
                _requests.update { list -> list.filterNot { it.id == id } }
            }
        }
    }

    /** Henter dem som venter på å få følge meg. Feiler det, vises bare varslene. */
    fun loadRequests() {
        requestsJob?.cancel()
        requestsJob = viewModelScope.launch {
            try {
                val all = mutableListOf<Account>()
                var next: String? = null
                repeat(MAX_REQUEST_PAGES) {
                    val page = Graph.api.followRequests(next)
                    all += page.items
                    next = page.next
                    if (next == null) {
                        _requests.value = all.distinctBy { it.id }
                        return@launch
                    }
                }
                _requests.value = all.distinctBy { it.id }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun answerRequest(account: Account, accept: Boolean) {
        if (account.id in _answering.value) return
        _answering.update { it + account.id }
        viewModelScope.launch {
            try {
                Graph.api.answerFollowRequest(account.id, accept)
                // En henting som startet før svaret, kan ellers legge forespørselen tilbake
                requestsJob?.cancel()
                _requests.update { list -> list.filterNot { it.id == account.id } }
                _items.update { list -> list.filterNot { it.type == "follow_request" && it.account.id == account.id } }
                Graph.toast(Graph.str(if (accept) R.string.request_accepted else R.string.request_rejected, "@" + account.acct))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Graph.toast(e.userMessage())
            } finally {
                _answering.update { it - account.id }
            }
        }
    }

    /** Kalles når brukeren går vekk fra varselsiden: alt som vises nå regnes som sett. */
    fun markSeen() {
        if (_filter.value == NotificationFilter.ALL) {
            val top = _items.value.firstOrNull()
            if (top != null && accountKey != null) {
                Graph.store.updateAccount(accountKey) { it.copy(lastSeenNotification = top.id) }
            }
        }
        _newCount.value = 0
    }

    private fun countNew(list: List<Notification>): Int {
        if (_filter.value != NotificationFilter.ALL) return 0
        val seen = Graph.store.accounts.firstOrNull { it.key == accountKey }?.lastSeenNotification
            ?: return 0 // aldri vært her før
        val idx = list.indexOfFirst { it.id == seen }
        return if (idx >= 0) idx else list.size // ikke funnet: alle på første side er nye
    }

    private var refreshJob: Job? = null
    private var moreJob: Job? = null

    /** Siste varsel serveren sendte (før filtrering i appen) – brukes til «hent flere». */
    private var cursor: String? = null

    /** Sikkerhetsnett: viser bare svar/omtaler selv om en tjener skulle ignorere filteret. */
    private fun matches(n: Notification, f: NotificationFilter) =
        f == NotificationFilter.ALL || n.type == "mention"

    fun setFilter(f: NotificationFilter) {
        if (f == _filter.value) return
        _filter.value = f
        _items.value = emptyList()
        cursor = null
        _paging.value = Paging()
        refresh()
    }

    fun ensureLoaded() {
        if (_items.value.isEmpty() && !_paging.value.refreshing) refresh()
    }

    fun refresh() {
        refreshJob?.cancel()
        moreJob?.cancel()
        val f = _filter.value
        refreshJob = viewModelScope.launch {
            _paging.update { it.copy(refreshing = true, loading = false, error = null) }
            try {
                val raw = Graph.api.notifications(null, f == NotificationFilter.REPLIES)
                cursor = raw.lastOrNull()?.id
                val fresh = raw.filter { matches(it, f) }
                _items.value = fresh
                _newCount.value = countNew(fresh)
                _paging.update { it.copy(refreshing = false, endReached = raw.isEmpty()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _paging.update { it.copy(refreshing = false, error = e.userMessage()) }
            }
        }
    }

    fun loadMore() {
        val p = _paging.value
        val from = cursor ?: return
        if (p.loading || p.refreshing || p.endReached) return
        val f = _filter.value
        moreJob = viewModelScope.launch {
            _paging.update { it.copy(loading = true) }
            try {
                val raw = Graph.api.notifications(from, f == NotificationFilter.REPLIES)
                cursor = raw.lastOrNull()?.id ?: from
                val known = _items.value.map { it.id }.toSet()
                _items.update { it + raw.filter { n -> matches(n, f) && n.id !in known } }
                _paging.update { it.copy(loading = false, endReached = raw.isEmpty()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _paging.update { it.copy(loading = false, error = e.userMessage()) }
            }
        }
    }
}

/** En liste over kontoer som hentes side for side fra [source]. */
open class AccountsViewModel(private val source: suspend (next: String?) -> Page<Account>) : ViewModel() {
    protected val _items = MutableStateFlow<List<Account>>(emptyList())
    val items: StateFlow<List<Account>> = _items.asStateFlow()
    private val _paging = MutableStateFlow(Paging(refreshing = true))
    val paging: StateFlow<Paging> = _paging.asStateFlow()
    private var next: String? = null
    private var job: Job? = null

    fun refresh() = load(first = true)

    fun ensureLoaded() {
        if (job == null) refresh()
    }

    fun loadMore() {
        if (_paging.value.loading || _paging.value.refreshing || next == null) return
        load(first = false)
    }

    private fun load(first: Boolean) {
        job?.cancel()
        job = viewModelScope.launch {
            _paging.update { it.copy(refreshing = first, loading = !first, error = null) }
            try {
                val page = source(if (first) null else next)
                next = page.next
                _items.update { old -> (if (first) page.items else old + page.items).distinctBy { it.id } }
                _paging.value = Paging(endReached = page.next == null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _paging.update { it.copy(refreshing = false, loading = false, error = e.userMessage()) }
            }
        }
    }
}

/** Dempede ([blocks] = false) eller blokkerte brukere. */
class HiddenAccountsViewModel(val blocks: Boolean) : AccountsViewModel({ Graph.api.hiddenAccounts(blocks, it) }) {
    fun undo(account: Account) {
        viewModelScope.launch {
            try {
                if (blocks) Graph.api.block(account.id, false) else Graph.api.mute(account.id, false)
                _items.update { list -> list.filterNot { it.id == account.id } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Graph.toast(e.userMessage())
            }
        }
    }
}
