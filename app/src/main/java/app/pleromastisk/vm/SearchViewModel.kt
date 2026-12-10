package app.pleromastisk.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pleromastisk.Graph
import app.pleromastisk.data.Account
import app.pleromastisk.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchState(
    val query: String = "",
    val loading: Boolean = false,
    val accounts: List<Account> = emptyList(),
    val hashtags: List<String> = emptyList(),
    val error: String? = null,
    val searched: Boolean = false,
    /** De siste søkene, nyeste først. Vises når søkefeltet er tomt. */
    val history: List<String> = emptyList(),
)

const val SearchHistorySize = 10

/** Legger [query] øverst i historikken: uten duplikater (store/små bokstaver likt), maks [max] søk. */
fun addToHistory(history: List<String>, query: String, max: Int = SearchHistorySize): List<String> {
    val q = query.trim()
    if (q.isBlank() || q == "@" || q == "#") return history
    return (listOf(q) + history.filterNot { it.equals(q, ignoreCase = true) }).take(max)
}

private val ValidTag = Regex("^[\\p{L}\\p{N}_]+$")

/**
 * Når brukeren skriver «#navn», skal «#navn» alltid være første treff – også hvis tjeneren ikke
 * kjenner emneknaggen ennå (da vises ingen innlegg, men den kan fortsatt åpnes).
 */
fun withTypedTag(typed: String, found: List<String>): List<String> {
    val t = typed.trim()
    if (!ValidTag.matches(t)) return found
    val rest = found.filterNot { it.equals(t, ignoreCase = true) }
    val exact = found.firstOrNull { it.equals(t, ignoreCase = true) } ?: t
    return listOf(exact) + rest
}

/**
 * Søk etter brukere og emneknagger.
 *  - «@navn» søker bare etter brukere
 *  - «#navn» søker bare etter emneknagger
 *  - vanlig tekst søker etter begge deler
 */
class SearchViewModel : ViewModel() {
    private val _state = MutableStateFlow(SearchState(history = Graph.store.searchHistory))
    val state: StateFlow<SearchState> = _state.asStateFlow()
    private var job: Job? = null

    /** Henter historikken på nytt (brukeren kan ha byttet konto). */
    fun reloadHistory() = _state.update { it.copy(history = Graph.store.searchHistory) }

    /** Lagrer søket som står i feltet nå (når man trykker «søk» eller åpner et treff). */
    fun rememberQuery() {
        val updated = addToHistory(Graph.store.searchHistory, _state.value.query)
        Graph.store.searchHistory = updated
        _state.update { it.copy(history = updated) }
    }

    fun removeFromHistory(q: String) {
        val updated = Graph.store.searchHistory.filterNot { it == q }
        Graph.store.searchHistory = updated
        _state.update { it.copy(history = updated) }
    }

    fun clearHistory() {
        Graph.store.searchHistory = emptyList()
        _state.update { it.copy(history = emptyList()) }
    }

    /** Kjører et søk fra historikken på nytt. */
    fun searchAgain(q: String) {
        _state.update { it.copy(query = q) }
        submit()
    }

    fun onQueryChange(q: String) {
        _state.update { it.copy(query = q) }
        job?.cancel()
        if (q.isBlank()) {
            _state.value = SearchState(history = _state.value.history)
            return
        }
        job = viewModelScope.launch {
            delay(450) // vent litt mens brukeren skriver
            run(q)
        }
    }

    fun submit() {
        val q = _state.value.query
        if (q.isBlank()) return
        rememberQuery()
        job?.cancel()
        job = viewModelScope.launch { run(q) }
    }

    fun clear() {
        job?.cancel()
        _state.value = SearchState(history = _state.value.history)
    }

    private suspend fun run(raw: String) {
        val q = raw.trim()
        val wantUsers = !q.startsWith("#")
        val wantTags = !q.startsWith("@")
        val term = q.removePrefix("@").removePrefix("#").trim()
        if (term.isBlank()) {
            _state.update { it.copy(loading = false, accounts = emptyList(), hashtags = emptyList(), searched = false) }
            return
        }
        _state.update { it.copy(loading = true, error = null) }
        try {
            coroutineScope {
                val users = if (wantUsers) async { Graph.api.search(term, "accounts", resolve = '@' in term) } else null
                val tags = if (wantTags) async { Graph.api.search(term, "hashtags", resolve = false) } else null
                val accounts = users?.await()?.accounts.orEmpty()
                var tagNames = tags?.await()?.tagNames.orEmpty()
                if (q.startsWith("#")) tagNames = withTypedTag(term, tagNames)
                _state.update {
                    it.copy(loading = false, accounts = accounts, hashtags = tagNames, searched = true)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, error = e.userMessage()) }
        }
    }
}
