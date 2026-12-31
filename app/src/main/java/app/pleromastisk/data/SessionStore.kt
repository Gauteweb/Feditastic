package app.pleromastisk.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale
import java.util.UUID

/** En innlogget bruker: instans, OAuth-klient, token og det appen husker om instansen. */
@Serializable
data class SavedAccount(
    /** Lokal nøkkel, uavhengig av instans og bruker-ID. */
    val key: String,
    val instance: String,
    val clientId: String,
    val clientSecret: String,
    val token: String,
    /** Fylles inn når innloggingen er bekreftet (verify_credentials). */
    val userId: String? = null,
    val acct: String = "",
    val displayName: String = "",
    val avatar: String = "",
    val maxChars: Int = SessionStore.DEFAULT_MAX_CHARS,
    val postFormats: List<String> = emptyList(),
    val altLimit: Int = SessionStore.DEFAULT_ALT_LIMIT,
    val features: List<String> = emptyList(),
    /** Instansens grenser for avstemninger; ellers Mastodons vanlige. */
    val pollOptions: Int = 4,
    val pollChars: Int = 50,
    val lastSeenNotification: String? = null,
    /** Om instansen er Pleroma; null til det er sjekket. */
    val isPleroma: Boolean? = null,
    /** Om instansen er Pixelfed (bildedeling: «Bilder» i stedet for «Hjem», ingen lister); null til det er sjekket. */
    val isPixelfed: Boolean? = null,
    /** Fargetemaet brukeren har valgt (id fra AppTheme); null = sist valgte tema i appen. */
    val theme: String? = null,
    /** Om bakgrunnsbildet vises for denne brukeren. */
    val showBackground: Boolean = true,
    /** Emneknaggene i den samlede emneknagg-feeden (uten «#»), i rekkefølgen de ble lagt til. */
    val feedTags: List<String> = emptyList(),
    /** Daglig påminnelse om å skrive dagbok (se DiaryReminder). */
    val diaryOn: Boolean = false,
    /** Når påminnelsen kommer, i minutter etter midnatt. */
    val diaryMinute: Int = 21 * 60,
    /** Synligheten dagboknotatet starter med når man trykker på påminnelsen. */
    val diaryVisibility: String = "private",
    /** Fast emneknagg i dagboknotater (uten «#»); tom = ingen, og da teller alle nye innlegg. */
    val diaryTag: String = "",
    /** Når det sist ble skrevet et dagboknotat i denne appen (millisekunder). */
    val diaryPostedAt: Long = 0,
) {
    /** «navn@instans», også for lokale brukere der instansen ikke står i acct. */
    val handle: String
        get() = when {
            acct.isBlank() -> instance.removePrefix("https://")
            "@" in acct -> acct
            else -> acct + "@" + instance.removePrefix("https://")
        }
}

/** En avstemning som skrives: alternativene (også tomme felt), flervalg og hvor lenge den varer. */
@Serializable
data class PollDraft(
    val options: List<String> = List(MIN_OPTIONS) { "" },
    val multiple: Boolean = false,
    val seconds: Int = 24 * 60 * 60,
) {
    /** Alternativene som sendes. */
    val filled: List<String> get() = options.map { it.trim() }.filter { it.isNotEmpty() }
    val hasDuplicates: Boolean get() = filled.distinct().size < filled.size
    val valid: Boolean get() = filled.size >= MIN_OPTIONS && !hasDuplicates

    companion object {
        const val MIN_OPTIONS = 2
    }
}

/** En lagret kladd til et nytt innlegg eller et svar (bare tekst og valg – vedlegg lagres ikke). */
@Serializable
data class Draft(
    val id: String,
    val text: String,
    val cw: String = "",
    val cwOn: Boolean = false,
    val visibility: String = "public",
    val markdown: Boolean = false,
    val language: String? = null,
    /** Når kladden sist ble lagret (millisekunder). */
    val savedAt: Long = 0,
    /** Innlegget kladden er et svar på, eller null for et nytt innlegg. */
    val replyToId: String? = null,
    val poll: PollDraft? = null,
)

/**
 * Lagrer brukerne lokalt (privat SharedPreferences). Én bruker er aktiv om gangen, og
 * egenskapene [instance], [token], [maxChars] osv. gjelder den aktive brukeren.
 */
class SessionStore(context: Context) {
    private val sp = context.getSharedPreferences("pleromastisk", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private var cache: List<SavedAccount>? = null

    /** Kalles når brukerlisten er endret (brukes til snarveiene på app-ikonet). */
    var onAccountsChanged: ((List<SavedAccount>) -> Unit)? = null

    init {
        migrateSingleAccount()
        // Før tema per bruker: brukerne som allerede finnes, beholder temaet appen hadde
        theme?.let { current ->
            if (accounts.any { it.theme == null }) saveAccounts(accounts.map { it.copy(theme = it.theme ?: current) })
        }
        migrateToAutoTheme()
    }

    // ---------- Brukere ----------

    @get:Synchronized
    val accounts: List<SavedAccount>
        get() = cache ?: runCatching {
            json.decodeFromString<List<SavedAccount>>(sp.getString("accounts", null) ?: "[]")
        }.getOrDefault(emptyList()).also { cache = it }

    @Synchronized
    private fun saveAccounts(list: List<SavedAccount>) {
        cache = list
        sp.edit().putString("accounts", json.encodeToString(list)).apply()
        onAccountsChanged?.invoke(list)
    }

    var activeKey: String?
        get() = sp.getString("active_account", null)?.takeIf { k -> accounts.any { it.key == k } }
        set(v) = sp.edit().putString("active_account", v).apply()

    val active: SavedAccount? get() = activeKey?.let { k -> accounts.firstOrNull { it.key == k } }

    @Synchronized
    fun updateAccount(key: String, change: (SavedAccount) -> SavedAccount) {
        saveAccounts(accounts.map { if (it.key == key) change(it) else it })
    }

    private fun updateActive(change: (SavedAccount) -> SavedAccount) {
        activeKey?.let { updateAccount(it, change) }
    }

    /** Legger til en ny bruker og gjør den aktiv. */
    @Synchronized
    fun addAccount(instance: String, clientId: String, clientSecret: String, token: String): SavedAccount {
        // En ny bruker starter med temaet som er i bruk nå
        val account = SavedAccount(UUID.randomUUID().toString(), instance, clientId, clientSecret, token, theme = theme, showBackground = showBackground)
        saveAccounts(accounts + account)
        activeKey = account.key
        return account
    }

    /**
     * Fjerner andre lagrede innlogginger for samme bruker på samme instans som [key]
     * (når man logger inn på nytt med en bruker man allerede har).
     */
    @Synchronized
    fun removeDuplicatesOf(key: String) {
        val me = accounts.firstOrNull { it.key == key } ?: return
        if (me.userId == null) return
        saveAccounts(accounts.filter { it.key == key || it.instance != me.instance || it.userId != me.userId })
    }

    /** Fjerner brukeren. Var den aktiv, blir den første gjenværende brukeren aktiv. */
    @Synchronized
    fun removeAccount(key: String) {
        val rest = accounts.filter { it.key != key }
        saveAccounts(rest)
        sp.edit().remove("drafts_$key").remove("home_position_$key").apply()
        if (sp.getString("active_account", null) == key) activeKey = rest.firstOrNull()?.key
    }

    // ---------- Den aktive brukeren ----------

    val instance: String? get() = active?.instance
    val token: String? get() = active?.token

    /** Siste kjente tegngrense. Faller tilbake til 5000 hvis instansen ikke oppgir noen. */
    var maxChars: Int
        get() = active?.maxChars ?: DEFAULT_MAX_CHARS
        set(v) = updateActive { it.copy(maxChars = v) }

    var postFormats: List<String>
        get() = active?.postFormats ?: emptyList()
        set(v) = updateActive { it.copy(postFormats = v) }

    /** Maks lengde på alt-tekst (Pleroma: description_limit). */
    var altLimit: Int
        get() = active?.altLimit ?: DEFAULT_ALT_LIMIT
        set(v) = updateActive { it.copy(altLimit = v) }

    /** Funksjoner instansen annonserer (f.eks. «editing»). */
    var features: List<String>
        get() = active?.features ?: emptyList()
        set(v) = updateActive { it.copy(features = v) }

    /** Den aktive brukeren er på en Pixelfed-instans. */
    val isPixelfed: Boolean get() = active?.isPixelfed == true

    // ---------- Innlogging som pågår ----------

    /** Instans og OAuth-klient for en innlogging som venter på svar fra nettleseren. */
    fun setPendingLogin(instance: String, clientId: String, clientSecret: String) {
        sp.edit()
            .putString("pending_instance", instance)
            .putString("pending_client_id", clientId)
            .putString("pending_client_secret", clientSecret)
            .apply()
    }

    /** (instans, client_id, client_secret) for innloggingen som pågår, eller null. */
    fun pendingLogin(): Triple<String, String, String>? {
        val i = sp.getString("pending_instance", null) ?: return null
        val id = sp.getString("pending_client_id", null) ?: return null
        val secret = sp.getString("pending_client_secret", null) ?: return null
        return Triple(i, id, secret)
    }

    fun clearPendingLogin() {
        sp.edit().remove("pending_instance").remove("pending_client_id").remove("pending_client_secret").apply()
    }

    /** Emneknaggene i den samlede emneknagg-feeden til den aktive brukeren. */
    var feedTags: List<String>
        get() = active?.feedTags ?: emptyList()
        set(v) = updateActive { it.copy(feedTags = v) }

    /** De siste søkene til den aktive brukeren, nyeste først. */
    var searchHistory: List<String>
        get() = activeKey?.let { k ->
            runCatching { json.decodeFromString<List<String>>(sp.getString("search_history_$k", null) ?: "[]") }
                .getOrDefault(emptyList())
        }.orEmpty()
        set(v) {
            val k = activeKey ?: return
            sp.edit().putString("search_history_$k", json.encodeToString(v)).apply()
        }

    /** Kladdene til den aktive brukeren, nyeste først (maks [MAX_DRAFTS]). */
    var drafts: List<Draft>
        get() = activeKey?.let { k ->
            runCatching { json.decodeFromString<List<Draft>>(sp.getString("drafts_$k", null) ?: "[]") }
                .getOrDefault(emptyList())
        }.orEmpty()
        set(v) {
            val k = activeKey ?: return
            sp.edit().putString("drafts_$k", json.encodeToString(v.sortedByDescending { it.savedAt })).apply()
        }

    /**
     * Lagrer kladden (erstatter en med samme id). Returnerer false hvis det allerede finnes
     * [MAX_DRAFTS] andre kladder.
     */
    @Synchronized
    fun saveDraft(draft: Draft): Boolean {
        val others = drafts.filter { it.id != draft.id }
        if (others.size >= MAX_DRAFTS) return false
        drafts = others + draft
        return true
    }

    @Synchronized
    fun deleteDraft(id: String) {
        drafts = drafts.filter { it.id != id }
    }

    /** Hvor brukeren [key] var i startfeeden: (øverst på skjermen, nyeste sett). Se [FeedPosition]. */
    fun homePosition(key: String): Pair<String, String>? =
        sp.getString("home_position_$key", null)?.split("\n")?.takeIf { it.size == 2 }?.let { it[0] to it[1] }

    fun setHomePosition(key: String, reading: String, newest: String) {
        // Skjermen kan fortsatt vises et øyeblikk etter at brukeren er logget ut
        if (accounts.any { it.key == key }) sp.edit().putString("home_position_$key", "$reading\n$newest").apply()
    }

    // ---------- Felles for alle brukere ----------

    private val postedHere: LinkedHashSet<String> by lazy {
        LinkedHashSet(sp.getString("posted_ids", "").orEmpty().split(",").filter { it.isNotBlank() })
    }

    /** Husker at dette innlegget ble postet fra appen (vises som «via Feditastic»). */
    @Synchronized
    fun rememberPosted(id: String) {
        postedHere.remove(id)
        postedHere.add(id)
        while (postedHere.size > 300) postedHere.remove(postedHere.first())
        sp.edit().putString("posted_ids", postedHere.joinToString(",")).apply()
    }

    @Synchronized
    fun wasPostedHere(id: String): Boolean = id in postedHere

    /** Sist valgte språk for nye innlegg (nb, nn eller en). Første gang: telefonens språk. */
    var language: String
        get() = sp.getString("language", null) ?: defaultLanguage()
        set(v) = sp.edit().putString("language", v).apply()

    /**
     * Sist valgte fargetema (id fra AppTheme). Brukes på innloggingsskjermen og for brukere som
     * ikke har valgt tema selv.
     */
    var theme: String?
        get() = sp.getString("theme", null)
        set(v) = sp.edit().putString("theme", v).apply()

    /** Skriftstørrelse (id fra FontSize), felles for alle brukere. */
    var fontSize: String?
        get() = sp.getString("font_size", null)
        set(v) = sp.edit().putString("font_size", v).apply()

    /** Vis teksten i innlegg med innholdsvarsel uten å måtte trykke; felles for alle brukere. */
    var expandWarnings: Boolean
        get() = sp.getBoolean("expand_warnings", false)
        set(v) = sp.edit().putBoolean("expand_warnings", v).apply()

    /** Vis sensitive bilder og videoer uten å måtte trykke; felles for alle brukere. */
    var showSensitive: Boolean
        get() = sp.getBoolean("show_sensitive", false)
        set(v) = sp.edit().putBoolean("show_sensitive", v).apply()

    /**
     * Sist valgte innstilling for bakgrunnsbildet. Brukes på innloggingsskjermen og som
     * utgangspunkt for nye brukere.
     */
    var showBackground: Boolean
        get() = sp.getBoolean("show_background", true)
        set(v) = sp.edit().putBoolean("show_background", v).apply()

    /** Om bakgrunnsbildet vises for den aktive brukeren (sist valgte hvis ingen er logget inn). */
    val activeShowBackground: Boolean get() = active?.showBackground ?: showBackground

    /** Lagrer valget for bakgrunnsbildet på den aktive brukeren, og som sist valgte. */
    fun saveShowBackground(show: Boolean) {
        showBackground = show
        updateActive { it.copy(showBackground = show) }
    }

    /** Temaet for den aktive brukeren, eller det sist valgte hvis brukeren ikke har valgt noe. */
    val activeTheme: String? get() = active?.theme ?: theme

    /** Lagrer temaet på den aktive brukeren, og som sist valgte tema. */
    fun saveTheme(id: String) {
        theme = id
        updateActive { it.copy(theme = id) }
    }

    /**
     * Før «Automatisk» tema: Mørk og Lys var de vanlige temaene. De blir automatiske (følger telefonens
     * lyse/mørke modus) én gang; de andre temaene beholdes. Senere valg av Mørk eller Lys står seg.
     */
    private fun migrateToAutoTheme() {
        if (sp.getBoolean("theme_auto_migrated", false)) return
        fun auto(id: String?) = if (id == "dark" || id == "light") "auto" else id
        theme?.let { theme = auto(it) }
        if (accounts.any { it.theme == "dark" || it.theme == "light" }) {
            saveAccounts(accounts.map { it.copy(theme = auto(it.theme)) })
        }
        sp.edit().putBoolean("theme_auto_migrated", true).apply()
    }

    /** Før flere brukere: én bruker lå i egne nøkler. Flyttes inn i brukerlisten første gang. */
    private fun migrateSingleAccount() {
        if (sp.contains("accounts")) return
        val instance = sp.getString("instance", null)
        val clientId = sp.getString("client_id", null)
        val clientSecret = sp.getString("client_secret", null)
        val token = sp.getString("token", null)
        val list = if (instance != null && clientId != null && clientSecret != null && token != null) {
            listOf(
                SavedAccount(
                    key = UUID.randomUUID().toString(),
                    instance = instance, clientId = clientId, clientSecret = clientSecret, token = token,
                    maxChars = sp.getInt("max_chars", DEFAULT_MAX_CHARS),
                    postFormats = sp.getString("post_formats", "").orEmpty().split(",").filter { it.isNotBlank() },
                    altLimit = sp.getInt("alt_limit", DEFAULT_ALT_LIMIT),
                    features = sp.getString("features", "").orEmpty().split(",").filter { it.isNotBlank() },
                    lastSeenNotification = sp.getString("last_seen_notification", null),
                ),
            )
        } else {
            emptyList()
        }
        saveAccounts(list)
        sp.edit()
            .putString("active_account", list.firstOrNull()?.key)
            .remove("instance").remove("client_id").remove("client_secret").remove("token")
            .remove("max_chars").remove("post_formats").remove("alt_limit").remove("features")
            .remove("last_seen_notification")
            .apply()
    }

    private fun defaultLanguage(): String = when (Locale.getDefault().language) {
        "nn" -> "nn"
        "nb", "no" -> "nb"
        else -> "en"
    }

    companion object {
        const val DEFAULT_MAX_CHARS = 5000
        const val DEFAULT_ALT_LIMIT = 1500
        const val MAX_DRAFTS = 3
    }
}
