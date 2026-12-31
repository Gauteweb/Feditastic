package app.pleromastisk.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

// Modellene dekker Mastodon-kompatibelt API som Pleroma (og f.eks. Akkoma) implementerer.
// Alle felt har standardverdier slik at avvikende instanser ikke knekker parsingen.

enum class TimelineKind { HOME, LOCAL, FEDERATED }

@Serializable
data class Emoji(
    val shortcode: String,
    val url: String = "",
    @SerialName("static_url") val staticUrl: String = "",
    val category: String? = null,
    @SerialName("visible_in_picker") val visibleInPicker: Boolean = true,
)

@Serializable
data class MastoList(
    val id: String,
    val title: String = "",
)

/** Egendefinert profilfelt («metadata»), f.eks. «Nettside» → lenke. [value] er HTML. */
@Serializable
data class AccountField(
    val name: String = "",
    val value: String = "",
    @SerialName("verified_at") val verifiedAt: String? = null,
)

@Serializable
data class Account(
    val id: String,
    val username: String = "",
    val acct: String = "",
    @SerialName("display_name") val displayName: String = "",
    val avatar: String = "",
    val header: String = "",
    val note: String = "",
    val url: String = "",
    @SerialName("followers_count") val followersCount: Int = 0,
    @SerialName("following_count") val followingCount: Int = 0,
    @SerialName("statuses_count") val statusesCount: Int = 0,
    val emojis: List<Emoji> = emptyList(),
    val bot: Boolean = false,
    val locked: Boolean = false,
    val fields: List<AccountField> = emptyList(),
    /** Mastodon: roller instansen har valgt å vise på profilen. */
    val roles: List<AccountRole> = emptyList(),
    /** Pleroma/Akkoma: admin-/moderatorflagg (bare med hvis brukeren viser rollen sin). */
    val pleroma: AccountPleroma? = null,
    /** Bare for egen konto (verify_credentials): bio og felt som ren tekst, til redigering. */
    val source: AccountSource? = null,
) {
    val name: String get() = displayName.ifBlank { username }

    /**
     * Har brukeren et eget toppbilde? Pixelfed og Mastodon sender en plassholder
     * (…/headers/missing.png) når det ikke finnes noe.
     */
    val hasHeader: Boolean get() = header.isNotBlank() && !header.endsWith("/missing.png")
}

/** Kildeteksten til egen profil. [note] og feltverdiene er ren tekst, ikke HTML. */
@Serializable
data class AccountSource(
    val note: String = "",
    val fields: List<AccountField> = emptyList(),
    val privacy: String = "public",
    val sensitive: Boolean = false,
)

@Serializable
data class AccountRole(
    val id: String = "",
    val name: String = "",
    /** Hex-farge, f.eks. «#ff3838», eller tom. */
    val color: String = "",
)

@Serializable
data class AccountPleroma(
    @SerialName("is_admin") val isAdmin: Boolean = false,
    @SerialName("is_moderator") val isModerator: Boolean = false,
)

@Serializable
data class MediaAttachment(
    val id: String = "",
    val type: String = "image",
    val url: String = "",
    @SerialName("preview_url") val previewUrl: String? = null,
    val description: String? = null,
    /** Opprinnelig adresse for vedlegg fra andre tjenere (Pleroma viser ellers en proxy-adresse). */
    @SerialName("remote_url") val remoteUrl: String? = null,
    /** Rå `meta`-blokk (størrelse m.m.). Tolkes defensivt – formatet varierer mellom tjenere. */
    val meta: JsonElement? = null,
) {
    val isVisual: Boolean
        get() = type == "image" || isVideo

    val isVideo: Boolean
        get() = type == "video" || type == "gifv"

    /** Bredde/høyde-forhold hvis instansen oppgir det. */
    val aspectRatio: Float?
        get() = runCatching {
            val o = (meta as? JsonObject)?.get("original") as? JsonObject
            val aspect = (o?.get("aspect") as? JsonPrimitive)?.doubleOrNull
            val w = (o?.get("width") as? JsonPrimitive)?.doubleOrNull
            val h = (o?.get("height") as? JsonPrimitive)?.doubleOrNull
            when {
                aspect != null && aspect > 0 -> aspect.toFloat()
                w != null && h != null && w > 0 && h > 0 -> (w / h).toFloat()
                else -> null
            }
        }.getOrNull()
}

@Serializable
data class Mention(
    val id: String = "",
    val username: String = "",
    val acct: String = "",
    val url: String = "",
)

@Serializable
data class PollOption(
    val title: String = "",
    @SerialName("votes_count") val votesCount: Int? = 0,
)

@Serializable
data class Poll(
    val id: String,
    val expired: Boolean = false,
    val multiple: Boolean = false,
    @SerialName("votes_count") val votesCount: Int = 0,
    val options: List<PollOption> = emptyList(),
    val voted: Boolean = false,
    @SerialName("own_votes") val ownVotes: List<Int>? = null,
)

@Serializable
data class Status(
    val id: String,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("in_reply_to_id") val inReplyToId: String? = null,
    val sensitive: Boolean = false,
    @SerialName("spoiler_text") val spoilerText: String = "",
    val visibility: String = "public",
    val uri: String = "",
    val url: String? = null,
    @SerialName("replies_count") val repliesCount: Int = 0,
    @SerialName("reblogs_count") val reblogsCount: Int = 0,
    @SerialName("favourites_count") val favouritesCount: Int = 0,
    val content: String = "",
    val reblog: Status? = null,
    val account: Account,
    @SerialName("media_attachments") val mediaAttachments: List<MediaAttachment> = emptyList(),
    val mentions: List<Mention> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val emojis: List<Emoji> = emptyList(),
    val favourited: Boolean = false,
    val reblogged: Boolean = false,
    val bookmarked: Boolean = false,
    /** Fremhevet (festet) på profilen. Oppgis bare for brukerens egne innlegg. */
    val pinned: Boolean = false,
    val poll: Poll? = null,
    val card: Card? = null,
    @SerialName("edited_at") val editedAt: String? = null,
    val application: AppInfo? = null,
    val language: String? = null,
    @SerialName("in_reply_to_account_id") val inReplyToAccountId: String? = null,
) {
    /** Svarer eller nevner kontoen [userId] (og er ikke skrevet av den selv). */
    fun addresses(userId: String?): Boolean =
        userId != null && account.id != userId &&
            (inReplyToAccountId == userId || mentions.any { it.id == userId })

    /** Har minst ett bilde eller én video (ikke bare lyd eller ukjente vedlegg). */
    val hasVisualMedia: Boolean
        get() = mediaAttachments.any { it.isVisual }
}

/** Emneknagg i et innlegg (navnet uten «#»). */
@Serializable
data class Tag(val name: String = "")

@Serializable
data class StatusSource(
    val id: String = "",
    val text: String = "",
    @SerialName("spoiler_text") val spoilerText: String = "",
    @SerialName("content_type") val contentType: String? = null,
)

/** Forhåndsvisning av en lenke (Open Graph), laget av instansen. */
@Serializable
data class Card(
    val url: String = "",
    val title: String = "",
    val description: String = "",
    val type: String = "link",
    val image: String? = null,
    @SerialName("provider_name") val providerName: String? = null,
)

/** Appen innlegget ble postet fra (finnes typisk bare for lokale innlegg). */
@Serializable
data class AppInfo(
    val name: String = "",
    val website: String? = null,
) {
    /** Navnet som vises. Eldre innlogginger er registrert under appens gamle navn «Pleromastisk». */
    val displayName: String
        get() = if (name.trim().equals("Pleromastisk", ignoreCase = true)) "Feditastic" else name.trim()
}

/** Svar fra /api/v2/search. Emneknagger tolkes defensivt (objekter eller rene tekststrenger). */
@Serializable
data class SearchResponse(
    val accounts: List<Account> = emptyList(),
    val hashtags: List<JsonElement> = emptyList(),
) {
    val tagNames: List<String>
        get() = hashtags.mapNotNull { e ->
            when (e) {
                is JsonObject -> (e["name"] as? JsonPrimitive)?.contentOrNull
                is JsonPrimitive -> e.contentOrNull
                else -> null
            }
        }.filter { it.isNotBlank() }
}

@Serializable
data class StatusContext(
    val ancestors: List<Status> = emptyList(),
    val descendants: List<Status> = emptyList(),
)

@Serializable
data class Notification(
    val id: String,
    val type: String = "",
    @SerialName("created_at") val createdAt: String = "",
    val account: Account,
    val status: Status? = null,
    val emoji: String? = null,
)

@Serializable
data class Relationship(
    val id: String = "",
    val following: Boolean = false,
    @SerialName("followed_by") val followedBy: Boolean = false,
    val requested: Boolean = false,
    val muting: Boolean = false,
    val blocking: Boolean = false,
)

@Serializable
data class MediaUploaded(val id: String)

@Serializable
data class AppRegistration(
    @SerialName("client_id") val clientId: String,
    @SerialName("client_secret") val clientSecret: String,
)

@Serializable
data class TokenResponse(@SerialName("access_token") val accessToken: String)

// /api/v1/instance – både Mastodon-formatet og Pleromas utvidelser
@Serializable
data class InstanceInfo(
    val title: String = "",
    /** Pleroma oppgir f.eks. «2.7.2 (compatible; Pleroma 2.6.3)». */
    val version: String = "",
    /** Kort beskrivelse (Mastodon: ren tekst, GoToSocial: HTML). */
    val description: String = "",
    val email: String = "",
    @SerialName("contact_account") val contactAccount: Account? = null,
    @SerialName("max_toot_chars") val maxTootChars: Int? = null,
    @SerialName("description_limit") val descriptionLimit: Int? = null,
    val configuration: InstanceConfig? = null,
    val pleroma: PleromaInfo? = null,
) {
    /** Pleroma (eller en forgrening som Akkoma), ikke Mastodon e.l. */
    val isPleroma: Boolean get() = pleroma != null || "pleroma" in version.lowercase()

    /** Pixelfed oppgir f.eks. «3.5.3 (compatible; Pixelfed 0.15.2)». */
    val isPixelfed: Boolean get() = "pixelfed" in version.lowercase()

    /** Største antall profilfelt; Mastodon oppgir det sjelden, og har da fire. */
    val maxProfileFields: Int
        get() = (pleroma?.metadata?.fieldsLimits?.maxFields ?: configuration?.accounts?.maxProfileFields)
            ?.takeIf { it > 0 } ?: 4
}

/** /api/v1/instance/extended_description (Mastodon 4+): den lange «Om»-teksten som HTML. */
@Serializable
data class ExtendedDescription(val content: String = "")

/** Én serverregel fra /api/v1/instance/rules. [hint] er en valgfri utdypning. */
@Serializable
data class InstanceRule(val id: String = "", val text: String = "", val hint: String = "")

@Serializable
data class InstanceConfig(
    val statuses: StatusesConfig? = null,
    val accounts: AccountsConfig? = null,
    val polls: PollsConfig? = null,
)

/** Grenser for avstemninger. */
@Serializable
data class PollsConfig(
    @SerialName("max_options") val maxOptions: Int? = null,
    @SerialName("max_characters_per_option") val maxCharsPerOption: Int? = null,
)

/** Grenser for kontoer (GoToSocial og nyere Mastodon oppgir antall profilfelt her). */
@Serializable
data class AccountsConfig(@SerialName("max_profile_fields") val maxProfileFields: Int? = null)

@Serializable
data class StatusesConfig(
    @SerialName("max_characters") val maxCharacters: Int? = null,
    /** Tekstformater for innlegg (GoToSocial, glitch-soc), f.eks. text/plain og text/markdown. */
    @SerialName("supported_mime_types") val supportedMimeTypes: List<String> = emptyList(),
)

@Serializable
data class PleromaInfo(val metadata: PleromaMetadata? = null)

@Serializable
data class PleromaMetadata(@SerialName("post_formats") val postFormats: List<String> = emptyList(),
    val features: List<String> = emptyList(),
    @SerialName("fields_limits") val fieldsLimits: FieldsLimits? = null,
)

/** Pleroma: hvor mange profilfelt en bruker kan ha, og hvor lange de kan være. */
@Serializable
data class FieldsLimits(
    @SerialName("max_fields") val maxFields: Int? = null,
    @SerialName("name_length") val nameLength: Int? = null,
    @SerialName("value_length") val valueLength: Int? = null,
)

/**
 * /api/pleroma/healthcheck: Pleromas egen helsesjekk. [healthy] mangler når administratoren har slått
 * sjekken av (svaret er da bare `{}`). Minnebruken er i MB; jobbtallene gjelder siden tjeneren startet.
 */
@Serializable
data class Healthcheck(
    val healthy: Boolean? = null,
    /** Databasetilkoblinger i bruk og ledige. */
    val active: Int = 0,
    val idle: Int = 0,
    @SerialName("pool_size") val poolSize: Int? = null,
    @SerialName("memory_used") val memoryUsed: Double? = null,
    @SerialName("job_queue_stats") val jobQueueStats: JobQueueStats? = null,
)

@Serializable
data class JobQueueStats(
    @SerialName("processed_jobs") val processedJobs: Long = 0,
    val queues: Map<String, JobStats> = emptyMap(),
)

@Serializable
data class JobStats(
    val success: Long = 0,
    val failure: Long = 0,
    @SerialName("processed_jobs") val processedJobs: Long = 0,
)
