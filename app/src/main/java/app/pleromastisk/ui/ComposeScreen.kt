package app.pleromastisk.ui

import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import android.text.Html
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pleromastisk.DiaryReminder
import app.pleromastisk.Graph
import app.pleromastisk.R
import app.pleromastisk.data.Draft
import app.pleromastisk.data.Emoji
import app.pleromastisk.data.PollDraft
import app.pleromastisk.data.SessionStore
import app.pleromastisk.userMessage
import coil.compose.AsyncImage
import app.pleromastisk.data.Account
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/** Et vedlegg i innlegget – enten nylig lastet opp fra telefonen eller eksisterende (ved redigering). */
private data class Attachment(
    val key: String,
    val uri: Uri?,
    val previewUrl: String?,
    val id: String?,
    val description: String = "",
)

internal val Visibilities = listOf("public", "unlisted", "private", "direct")

/** Stor forbokstav i starten av hver setning og hver ny linje (tastaturet tar seg av det). */
private val SentenceCase = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

@Composable
private fun languageName(code: String): String = stringResource(
    when (code) {
        "nn" -> R.string.lang_nn
        "en" -> R.string.lang_en
        else -> R.string.lang_nb
    },
)

@Composable
internal fun visibilityLabel(v: String): String = stringResource(
    when (v) {
        "unlisted" -> R.string.vis_unlisted
        "private" -> R.string.vis_private
        "direct" -> R.string.vis_direct
        else -> R.string.vis_public
    },
)

/** Synligheten et nytt innlegg starter med: den valgte for dagboknotater, ellers offentlig. */
private fun diaryVisibility(diary: Boolean): String {
    val chosen = Graph.store.active?.diaryVisibility.takeIf { diary } ?: return "public"
    // Pixelfed har ikke «Direkte»; kun følgere er det nærmeste
    return if (chosen == "direct" && Graph.store.isPixelfed) "private" else chosen
}

@Composable
fun ComposeScreen(
    replyId: String?,
    replyMentions: String?,
    replyTags: String?,
    replyVisibility: String?,
    editId: String?,
    /** Dagboknotat: starter med synligheten og emneknaggen fra innstillingene. */
    diary: Boolean,
    maxChars: Int,
    altLimit: Int,
    postFormats: List<String>,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focus = remember { FocusRequester() }
    val editing = editId != null

    /** Innlegget det svares på. Endres når man åpner en kladd, som kan være et svar på noe annet eller et nytt innlegg. */
    var replyTarget by rememberSaveable { mutableStateOf(replyId) }
    val diaryTag = remember { Graph.store.active?.diaryTag?.takeIf { diary && it.isNotBlank() } }
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(
            // Emneknaggen står under teksten, med markøren øverst
            if (diary) TextFieldValue(diaryTag?.let { "\n\n#$it" }.orEmpty(), TextRange(0))
            else replyDraft(replyMentions, replyTags),
        )
    }
    var cwOn by rememberSaveable { mutableStateOf(false) }
    var cw by rememberSaveable { mutableStateOf("") }
    var visibility by rememberSaveable { mutableStateOf(replyVisibility ?: diaryVisibility(diary)) }
    var markdown by rememberSaveable { mutableStateOf(false) }
    var showMarkdownHelp by rememberSaveable { mutableStateOf(false) }
    // Språk: nye innlegg starter med sist brukte valg. Ved redigering brukes innleggets eget språk
    // (null hvis det er et annet språk enn de tre vi tilbyr – da endres det ikke).
    var language by rememberSaveable { mutableStateOf<String?>(if (editId != null) null else Graph.store.language) }
    var originalLanguage by remember { mutableStateOf<String?>(null) }
    var langMenu by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var loadingEdit by remember { mutableStateOf(editing) }
    var visMenu by remember { mutableStateOf(false) }
    // Avstemning: innholdet beholdes om man slår den av og på igjen
    var pollOn by rememberSaveable { mutableStateOf(false) }
    var pollDraft by rememberSaveable(stateSaver = PollDraftSaver) { mutableStateOf(PollDraft()) }
    val poll = pollDraft.takeIf { pollOn }
    var emojiOpen by rememberSaveable { mutableStateOf(false) }
    var altTarget by remember { mutableStateOf<Attachment?>(null) }
    var altSaving by remember { mutableIntStateOf(0) }
    val keyboard = LocalSoftwareKeyboardController.current
    val attachments = remember { mutableStateListOf<Attachment>() }

    // Kladder: for nye innlegg og svar (ikke redigering)
    val draftsAllowed = !editing
    val drafts = remember { mutableStateListOf<Draft>().apply { if (draftsAllowed) addAll(Graph.store.drafts) } }
    /** Kladden som er åpen nå (lagres den igjen, erstattes den). */
    var draftId by rememberSaveable { mutableStateOf<String?>(null) }
    /** Innholdet slik det sist ble lagret eller åpnet, så vi vet om noe er endret siden. */
    var savedSnapshot by rememberSaveable { mutableStateOf<String?>(null) }
    var draftsOpen by remember { mutableStateOf(false) }
    var askSaveOnLeave by remember { mutableStateOf(false) }
    /** Kladden som skal åpnes når man har svart på om det man skrev skal lagres. */
    var openNext by remember { mutableStateOf<Draft?>(null) }

    val markdownSupported = "text/markdown" in postFormats
    val length = text.text.codePointCount(0, text.text.length)
    val over = length > maxChars
    val uploading = attachments.any { it.id == null }
    // Pixelfed avviser nye innlegg uten bilde eller video («Empty statuses are not allowed»); svar kan være bare tekst
    val pixelfed = Graph.store.isPixelfed
    val needsMedia = pixelfed && replyTarget == null && !editing && attachments.isEmpty()
    val canSend = !sending && !loadingEdit && !over && !uploading && altSaving == 0 && !needsMedia &&
        // En avstemning må ha et spørsmål, og kan ikke ha vedlegg
        (if (poll != null) poll.valid && attachments.isEmpty() && text.text.isNotBlank()
        else text.text.isNotBlank() || attachments.isNotEmpty())

    fun currentDraft(id: String) = Draft(
        id = id, text = text.text, cw = cw, cwOn = cwOn, visibility = visibility,
        markdown = markdown, language = language, savedAt = System.currentTimeMillis(),
        replyToId = replyTarget, poll = pollDraft.takeIf { pollOn },
    )

    fun snapshot() = listOf(text.text, cw, cwOn, visibility, markdown, language, pollDraft.takeIf { pollOn }).joinToString("\u0000")

    // Et urørt dagboknotat (bare emneknaggen) eller svar (bare omtalene) er ikke noe å lagre som kladd
    val untouched = rememberSaveable { if (diary || replyId != null) snapshot() else "" }
    val hasContent = text.text.isNotBlank() || (cwOn && cw.isNotBlank()) || poll?.filled?.isNotEmpty() == true
    val unsaved = draftsAllowed && hasContent && snapshot() != savedSnapshot && snapshot() != untouched
    val draftsFull = drafts.size >= SessionStore.MAX_DRAFTS && drafts.none { it.id == draftId }

    fun refreshDrafts() {
        drafts.clear()
        drafts.addAll(Graph.store.drafts)
    }

    /** Lagrer det som er skrevet som kladd. Returnerer false hvis det ikke er plass. */
    fun saveDraft(): Boolean {
        val d = currentDraft(draftId ?: UUID.randomUUID().toString())
        if (!Graph.store.saveDraft(d)) {
            Graph.toast(Graph.str(R.string.drafts_full, SessionStore.MAX_DRAFTS))
            return false
        }
        draftId = d.id
        savedSnapshot = snapshot()
        refreshDrafts()
        Graph.toast(Graph.str(R.string.draft_saved))
        return true
    }

    fun openDraft(d: Draft) {
        text = TextFieldValue(d.text, TextRange(d.text.length))
        cw = d.cw
        cwOn = d.cwOn
        visibility = if (pixelfed && d.visibility == "direct") "public" else d.visibility
        markdown = d.markdown && markdownSupported
        language = d.language ?: language
        replyTarget = d.replyToId
        pollOn = d.poll != null
        pollDraft = d.poll ?: PollDraft()
        draftId = d.id
        savedSnapshot = snapshot()
        runCatching { focus.requestFocus() }
    }

    fun deleteDraft(d: Draft) {
        Graph.store.deleteDraft(d.id)
        if (d.id == draftId) {
            draftId = null
            savedSnapshot = null
        }
        refreshDrafts()
    }

    // Svarer man på et innlegg man har en kladd til, fortsetter man på den
    var draftChecked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (draftChecked) return@LaunchedEffect
        draftChecked = true
        if (replyId == null) return@LaunchedEffect
        drafts.firstOrNull { it.replyToId == replyId }?.let {
            openDraft(it)
            Graph.toast(Graph.str(R.string.draft_continued))
        }
    }

    /** Går videre etter spørsmålet om å lagre: til kladden som skulle åpnes, eller ut av skjermen. */
    fun proceed() {
        val next = openNext
        openNext = null
        if (next != null) openDraft(next) else onClose()
    }

    /** Avbryt / tilbake: spør om å lagre som kladd hvis noe er skrevet og ikke lagret. */
    fun leave() {
        if (unsaved && !sending) askSaveOnLeave = true else onClose()
    }

    BackHandler(enabled = unsaved && !sending) { askSaveOnLeave = true }

    // Redigering: hent innleggets kildetekst og eksisterende vedlegg.
    LaunchedEffect(editId) {
        if (editId == null) return@LaunchedEffect
        try {
            val st = Graph.api.status(editId)
            val src = runCatching { Graph.api.statusSource(editId) }.getOrNull()
            val body = src?.text
                ?: Html.fromHtml(st.content, Html.FROM_HTML_MODE_LEGACY).toString().trim()
            text = TextFieldValue(body, TextRange(body.length))
            cw = src?.spoilerText ?: st.spoilerText
            cwOn = cw.isNotBlank()
            visibility = st.visibility
            markdown = src?.contentType == "text/markdown"
            originalLanguage = normalizePostLanguage(st.language)
            language = originalLanguage
            attachments.clear()
            st.mediaAttachments.forEach { m ->
                attachments.add(
                    Attachment(
                        key = m.id, uri = null, previewUrl = m.previewUrl ?: m.url,
                        id = m.id, description = m.description.orEmpty(),
                    ),
                )
            }
            loadingEdit = false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Graph.toast(e.userMessage())
            onClose()
        }
    }

    fun addMedia(uris: List<Uri>) {
        uris.forEach { uri ->
            if (attachments.size >= 4) return@forEach
            val key = uri.toString()
            attachments.add(Attachment(key, uri, null, null))
            scope.launch {
                try {
                    val up = Graph.api.uploadMedia(context.contentResolver, uri)
                    val i = attachments.indexOfFirst { it.key == key }
                    if (i >= 0) attachments[i] = attachments[i].copy(id = up.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    attachments.removeAll { it.key == key }
                    Graph.toast(Graph.str(R.string.compose_upload_failed) + ": " + e.userMessage())
                }
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(4)) { addMedia(it) }

    // Delt fra en annen app: legg teksten til i innlegget og last opp bildene/videoene
    if (!editing) {
        LaunchedEffect(Unit) {
            PendingShare.content.collect { shared ->
                if (shared == null) return@collect
                PendingShare.content.value = null
                if (shared.text.isNotBlank()) {
                    val joined = if (text.text.isBlank()) shared.text else text.text.trimEnd() + "\n\n" + shared.text
                    text = TextFieldValue(joined, TextRange(joined.length))
                }
                if (shared.media.size > 4 - attachments.size) Graph.toast(Graph.str(R.string.share_too_many_media))
                addMedia(shared.media)
            }
        }
    }

    LaunchedEffect(Unit) { if (!editing) focus.requestFocus() }

    // Forslag når man skriver «@navn»: søker blant kontoer jeg følger (litt forsinket, så vi
    // ikke spør tjeneren for hvert tastetrykk).
    val mentionQuery = mentionQueryAt(text.text, text.selection.start, text.selection.end)
    var suggestions by remember { mutableStateOf<List<Account>>(emptyList()) }
    LaunchedEffect(mentionQuery?.query) {
        val q = mentionQuery?.query
        if (q == null) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(250)
        suggestions = try {
            Graph.api.searchFollowing(q)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun insertEmoji(e: Emoji) {
        text = text.withEmoji(e)
    }

    /** Markdown-knappene: omslutter markeringen eller setter tegn først på linjen. */
    fun applyMarkdown(edit: (String, Int, Int) -> MdEdit) {
        val r = edit(text.text, text.selection.start, text.selection.end)
        text = TextFieldValue(r.text, TextRange(r.selStart, r.selEnd))
        runCatching { focus.requestFocus() }
    }

    fun saveAlt(target: Attachment, description: String) {
        val i = attachments.indexOfFirst { it.key == target.key }
        if (i >= 0) attachments[i] = attachments[i].copy(description = description)
        val id = target.id ?: return
        scope.launch {
            altSaving++
            try {
                Graph.api.updateMedia(id, description)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Graph.toast(Graph.str(R.string.alt_update_failed) + ": " + e.userMessage())
            } finally {
                altSaving--
            }
        }
    }

    fun send() {
        val account = Graph.store.activeKey
        scope.launch {
            sending = true
            try {
                val contentType = if (postFormats.isEmpty()) null
                else if (markdown && markdownSupported) "text/markdown" else "text/plain"
                val mediaIds = attachments.mapNotNull { it.id }
                if (editId != null) {
                    Graph.api.editStatus(
                        id = editId,
                        text = text.text,
                        spoiler = if (cwOn) cw else null,
                        mediaIds = mediaIds,
                        contentType = contentType,
                        // Språk sendes bare hvis brukeren har endret det
                        language = language?.takeIf { it != originalLanguage },
                    )
                    Graph.toast(Graph.str(R.string.compose_updated))
                } else {
                    val sent = Graph.api.postStatus(
                        text = text.text,
                        visibility = visibility,
                        spoiler = if (cwOn) cw else null,
                        replyTo = replyTarget,
                        mediaIds = mediaIds,
                        contentType = contentType,
                        language = language,
                        poll = poll,
                    )
                    language?.let { Graph.store.language = it }
                    account?.let { DiaryReminder.posted(it, sent) }
                    // Kladden er publisert og trengs ikke lenger
                    draftId?.let { Graph.store.deleteDraft(it) }
                    Graph.toast(Graph.str(R.string.compose_published))
                }
                Graph.posted.tryEmit(Unit)
                onClose()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Graph.toast(e.userMessage())
            } finally {
                sending = false
            }
        }
    }

    if (showMarkdownHelp) MarkdownHelpDialog(onDismiss = { showMarkdownHelp = false })

    if (draftsOpen) {
        DraftsDialog(
            drafts = drafts,
            currentId = draftId,
            canSave = hasContent && !draftsFull,
            full = draftsFull,
            onSave = { saveDraft() },
            onOpen = { d ->
                draftsOpen = false
                when {
                    !unsaved -> openDraft(d)
                    // Kladden er åpen allerede, med endringer som ikke er lagret: behold dem
                    d.id == draftId -> Unit
                    else -> { openNext = d; askSaveOnLeave = true }
                }
            },
            onDelete = ::deleteDraft,
            onDismiss = { draftsOpen = false },
        )
    }

    if (askSaveOnLeave) {
        AlertDialog(
            onDismissRequest = { askSaveOnLeave = false; openNext = null },
            modifier = Modifier.border(1.dp, PT.Border),
            containerColor = PT.Fg,
            title = {
                Text(stringResource(R.string.draft_leave_title), color = PT.TopBarText, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    if (draftsFull) stringResource(R.string.drafts_full, SessionStore.MAX_DRAFTS)
                    else stringResource(R.string.draft_leave_text),
                    color = PT.FgText,
                )
            },
            confirmButton = {
                if (!draftsFull) {
                    TextButton(onClick = {
                        askSaveOnLeave = false
                        if (saveDraft()) proceed() else openNext = null
                    }) { Text(stringResource(R.string.draft_save), color = PT.Link) }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { askSaveOnLeave = false; openNext = null }) {
                        Text(stringResource(R.string.draft_keep_writing), color = PT.Link)
                    }
                    TextButton(onClick = { askSaveOnLeave = false; proceed() }) {
                        Text(stringResource(R.string.draft_discard), color = PT.Orange)
                    }
                }
            },
        )
    }

    altTarget?.let { target ->
        AltTextDialog(
            attachment = target,
            limit = altLimit,
            onSave = { desc -> altTarget = null; saveAlt(target, desc) },
            onDismiss = { altTarget = null },
        )
    }

    // Svar: dialogen kan dras ned så innlegget man svarer på vises over den
    val peek = rememberReplyPeekState()

    Column(Modifier.fillMaxSize().imePadding()) {
        Box(Modifier.fillMaxWidth().background(PT.TopBar).statusBarsPadding())
        replyTarget?.let { ReplyPeek(it, peek) }

        // Topp: tittel
        Column(
            Modifier.fillMaxWidth().background(PT.TopBar)
                .then(if (replyTarget != null) Modifier.replyPeekHandle(peek) else Modifier),
        ) {
            if (replyTarget != null) {
                if (peek.fraction > 0f) HorizontalDivider(color = PT.Border)
                ReplyPeekGrip()
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(
                        when {
                            editing -> R.string.compose_edit_title
                            replyTarget != null -> R.string.compose_reply_title
                            else -> R.string.compose_title
                        },
                    ),
                    modifier = Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 14.dp),
                    color = PT.TopBarText, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                )
                if (draftsAllowed) {
                    IconButton(onClick = { draftsOpen = true }, modifier = Modifier.padding(end = 4.dp)) {
                        Icon(
                            Icons.Filled.Drafts,
                            stringResource(R.string.drafts_button, drafts.size, SessionStore.MAX_DRAFTS),
                            tint = PT.TopBarText,
                        )
                    }
                }
                // Hjelp til Markdown vises bare når Markdown er slått på
                if (markdown && markdownSupported) {
                    IconButton(onClick = { showMarkdownHelp = true }, modifier = Modifier.padding(end = 4.dp)) {
                        Icon(Icons.Filled.Info, stringResource(R.string.markdown_help_button), tint = PT.TopBarText)
                    }
                }
            }
            HorizontalDivider(color = PT.Border)
        }

        // Midten: tekstfelt
        if (loadingEdit) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PT.Link, strokeWidth = 2.dp, modifier = Modifier.size(32.dp))
            }
        } else {
            Column(
                Modifier
                    .weight(1f)
                    .then(if (replyTarget != null) Modifier.nestedScroll(peek.nestedScroll) else Modifier)
                    .verticalScroll(rememberScrollState())
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (cwOn) {
                    OutlinedTextField(
                        value = cw, onValueChange = { cw = it },
                        label = { Text(stringResource(R.string.compose_cw_label)) },
                        singleLine = true, shape = RectangleShape, colors = ptFieldColors(),
                        keyboardOptions = SentenceCase,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (markdown && markdownSupported) {
                    // Knapper som setter inn Markdown-koder der markøren står
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            Triple("#", R.string.md_btn_heading) { applyMarkdown { t, a, b -> prefixLines(t, a, b, "# ") } },
                            Triple("**", R.string.md_bold) { applyMarkdown { t, a, b -> wrapMarkdown(t, a, b, "**") } },
                            Triple("*", R.string.md_italic) { applyMarkdown { t, a, b -> wrapMarkdown(t, a, b, "*") } },
                            Triple("~~", R.string.md_strike) { applyMarkdown { t, a, b -> wrapMarkdown(t, a, b, "~~") } },
                            Triple("`", R.string.md_code) { applyMarkdown { t, a, b -> wrapMarkdown(t, a, b, "`") } },
                            Triple(">", R.string.md_quote) { applyMarkdown { t, a, b -> prefixLines(t, a, b, "> ") } },
                        ).forEach { (label, desc, action) ->
                            val d = stringResource(desc)
                            PButton(
                                text = label, onClick = action,
                                modifier = Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = d },
                            )
                        }
                        PButton(
                            text = "", icon = Icons.Filled.Link,
                            description = stringResource(R.string.md_link),
                            onClick = { applyMarkdown(::insertLink) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.compose_hint)) },
                    // Temaet bruker monospace i inndatafelt
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                    keyboardOptions = SentenceCase,
                    shape = RectangleShape, colors = ptFieldColors(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp).focusRequester(focus),
                )
                Text(
                    stringResource(R.string.char_counter, length, maxChars),
                    // Boks i samme stil som «Skriv»-knappen, så telleren synes uansett bakgrunnsbilde
                    color = PT.Fg,
                    fontWeight = if (over) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .align(Alignment.End)
                        .background(if (over) PT.Orange else PT.Link)
                        .border(1.dp, PT.Border)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                )
                if (needsMedia) {
                    Text(stringResource(R.string.compose_pixelfed_needs_media), color = PT.Muted, fontSize = 13.sp)
                }
                if (poll != null) {
                    val account = remember { Graph.store.active }
                    PollEditor(poll, account?.pollOptions ?: 4, account?.pollChars ?: 50) { pollDraft = it }
                    // Delt fra en annen app, eller lagt ved før en kladd med avstemning ble åpnet
                    if (attachments.isNotEmpty()) {
                        Text(stringResource(R.string.poll_no_media), color = PT.Orange, fontSize = 13.sp)
                    }
                }
                if (attachments.isNotEmpty()) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        attachments.forEach { a ->
                            Box(
                                Modifier
                                    .size(96.dp)
                                    .border(1.dp, PT.Border)
                                    .background(PT.Fg)
                                    // Trykk på bildet for å legge inn alt-tekst
                                    .clickable(enabled = a.id != null) { altTarget = a },
                            ) {
                                AsyncImage(
                                    model = a.uri ?: a.previewUrl, contentDescription = a.description,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (a.id == null) {
                                    CircularProgressIndicator(
                                        Modifier.size(24.dp).align(Alignment.Center),
                                        color = PT.Link, strokeWidth = 2.dp,
                                    )
                                }
                                // ALT-merke: grønt når alt-tekst er satt, oransje «+ ALT» når den mangler
                                val hasAlt = a.description.isNotBlank()
                                Text(
                                    stringResource(if (hasAlt) R.string.alt_badge else R.string.alt_add_badge),
                                    color = if (hasAlt) PT.Fg else PT.Orange,
                                    fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .background(if (hasAlt) PT.TopBarText else PT.Fg.copy(alpha = 0.85f))
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                )
                                Icon(
                                    Icons.Filled.Close, stringResource(R.string.compose_remove_attachment), tint = PT.Text,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .background(PT.Fg.copy(alpha = 0.8f))
                                        .clickable { attachments.remove(a) }
                                        .padding(4.dp)
                                        .size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (mentionQuery != null && suggestions.isNotEmpty()) {
            MentionSuggestions(suggestions) { acc ->
                text = insertMention(text, mentionQuery, acc.acct)
                suggestions = emptyList()
            }
        }

        if (emojiOpen) EmojiPicker(onPick = ::insertEmoji)

        // Bunn: verktøy + knapper
        Column(Modifier.fillMaxWidth().background(PT.Fg).navigationBarsPadding()) {
            HorizontalDivider(color = PT.Border)
            Row(
                // Rullbar som sikkerhet på smale skjermer
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PButton(
                    text = "", icon = Icons.Filled.Image,
                    description = stringResource(R.string.compose_attach),
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    },
                    enabled = attachments.size < 4 && !loadingEdit && !pollOn,
                )
                // Pixelfed har ikke avstemninger, og en eksisterende avstemning kan ikke endres
                if (!pixelfed && !editing) {
                    PButton(
                        text = "", icon = Icons.Filled.Poll,
                        description = stringResource(R.string.poll_title),
                        onClick = { pollOn = !pollOn }, filled = pollOn,
                        enabled = pollOn || attachments.isEmpty(),
                    )
                }
                PButton(
                    text = "", icon = Icons.Filled.Warning,
                    description = stringResource(R.string.compose_cw_toggle),
                    onClick = { cwOn = !cwOn }, filled = cwOn,
                )
                PButton(
                    text = "", icon = Icons.Filled.EmojiEmotions,
                    description = stringResource(R.string.compose_emoji),
                    onClick = {
                        emojiOpen = !emojiOpen
                        if (emojiOpen) keyboard?.hide()
                    },
                    filled = emojiOpen,
                )
                Box {
                    PButton(
                        text = language?.uppercase() ?: "–",
                        icon = Icons.Filled.Translate,
                        description = stringResource(R.string.language_label) +
                            (language?.let { ": " + languageName(it) } ?: ""),
                        onClick = { langMenu = true },
                        enabled = !loadingEdit,
                    )
                    DropdownMenu(expanded = langMenu, onDismissRequest = { langMenu = false }) {
                        PostLanguages.forEach { code ->
                            val selected = code == language
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        languageName(code) + " ($code)",
                                        color = if (selected) PT.TopBarText else PT.FgText,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                onClick = { language = code; langMenu = false },
                            )
                        }
                    }
                }
                Box {
                    // Synlighet kan ikke endres når man redigerer et eksisterende innlegg
                    // Bare ikon (uten tekst) – valgene med navn vises i menyen når du trykker
                    PButton(
                        text = "", icon = visibilityIcon(visibility),
                        description = stringResource(R.string.visibility) + ": " + visibilityLabel(visibility),
                        onClick = { visMenu = true },
                        enabled = !editing,
                    )
                    DropdownMenu(expanded = visMenu, onDismissRequest = { visMenu = false }) {
                        // Pixelfed tillater ikke direktemeldinger som innlegg («Direct visibility is not available»)
                        Visibilities.filter { !pixelfed || it != "direct" }.forEach { v ->
                            DropdownMenuItem(
                                text = { Text(visibilityLabel(v)) },
                                leadingIcon = { Icon(visibilityIcon(v), null) },
                                onClick = { visibility = v; visMenu = false },
                            )
                        }
                    }
                }
                if (markdownSupported) {
                    PButton(
                        text = stringResource(R.string.compose_markdown),
                        onClick = { markdown = !markdown }, filled = markdown,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PButton(stringResource(R.string.cancel), { leave() }, Modifier.weight(1f))
                PButton(
                    stringResource(if (editing) R.string.compose_update else R.string.compose_publish),
                    { send() }, Modifier.weight(1f),
                    enabled = canSend, filled = true,
                )
            }
        }
    }
}

/** Listen over kladder: lagre det som er skrevet, åpne eller slette en kladd. */
@Composable
private fun DraftsDialog(
    drafts: List<Draft>,
    currentId: String?,
    canSave: Boolean,
    full: Boolean,
    onSave: () -> Unit,
    onOpen: (Draft) -> Unit,
    onDelete: (Draft) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, PT.Border),
        containerColor = PT.Fg,
        title = {
            Text(
                stringResource(R.string.drafts_title, drafts.size, SessionStore.MAX_DRAFTS),
                color = PT.TopBarText, fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PButton(
                    stringResource(if (currentId != null && drafts.any { it.id == currentId }) R.string.draft_update else R.string.draft_save),
                    onSave, Modifier.fillMaxWidth(), enabled = canSave, filled = true,
                )
                if (full) {
                    Text(stringResource(R.string.drafts_full, SessionStore.MAX_DRAFTS), color = PT.Muted, fontSize = 13.sp)
                }
                if (drafts.isEmpty()) {
                    Text(stringResource(R.string.drafts_empty), color = PT.Muted)
                }
                drafts.forEach { d ->
                    val current = d.id == currentId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (current) PT.Link else PT.Border)
                            .clickable { onOpen(d) }
                            .padding(start = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            val preview = d.text.ifBlank { d.cw }.ifBlank { d.poll?.filled?.joinToString(" / ").orEmpty() }.trim()
                            Text(
                                preview.ifBlank { stringResource(R.string.draft_untitled) },
                                color = PT.FgText, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                (if (d.replyToId != null) stringResource(R.string.draft_reply) + " · " else "") + DateUtils.formatDateTime(
                                    context, d.savedAt,
                                    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
                                ) + if (current) " · " + stringResource(R.string.draft_current) else "",
                                color = PT.Muted, style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        IconButton(onClick = { onDelete(d) }) {
                            Icon(Icons.Filled.Delete, stringResource(R.string.draft_delete), tint = PT.Muted)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.markdown_help_close), color = PT.Link) }
        },
    )
}

/** Dialog for alt-tekst: forhåndsvisning av bildet, tekstfelt og teller mot instansens grense. */
@Composable
private fun AltTextDialog(
    attachment: Attachment,
    limit: Int,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember(attachment.key) { mutableStateOf(attachment.description) }
    val over = value.length > limit
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, PT.Border),
        containerColor = PT.Fg,
        title = {
            Text(stringResource(R.string.alt_title), color = PT.TopBarText, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AsyncImage(
                    model = attachment.uri ?: attachment.previewUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .background(PT.Bg)
                        .border(1.dp, PT.Border),
                )
                OutlinedTextField(
                    value = value, onValueChange = { value = it },
                    placeholder = { Text(stringResource(R.string.alt_hint)) },
                    minLines = 3, maxLines = 8,
                    keyboardOptions = SentenceCase,
                    shape = RectangleShape, colors = ptFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.char_counter, value.length, limit),
                    color = if (over) PT.Orange else PT.Muted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.align(Alignment.End),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(value.trim()) }, enabled = !over) {
                Text(stringResource(R.string.alt_save), color = PT.Link)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = PT.Link) }
        },
    )
}

/** Oversikt over de vanligste Markdown-kodene. */
@Composable
private fun MarkdownHelpDialog(onDismiss: () -> Unit) {
    val items = listOf(
        R.string.md_heading_syntax to R.string.md_heading,
        R.string.md_bold_syntax to R.string.md_bold,
        R.string.md_italic_syntax to R.string.md_italic,
        R.string.md_strike_syntax to R.string.md_strike,
        R.string.md_bullets_syntax to R.string.md_bullets,
        R.string.md_numbers_syntax to R.string.md_numbers,
        R.string.md_code_syntax to R.string.md_code,
        R.string.md_codeblock_syntax to R.string.md_codeblock,
        R.string.md_quote_syntax to R.string.md_quote,
        R.string.md_link_syntax to R.string.md_link,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, PT.Border),
        containerColor = PT.Fg,
        title = {
            Text(stringResource(R.string.markdown_help_title), color = PT.TopBarText, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for ((syntax, label) in items) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(label), color = PT.Muted, style = MaterialTheme.typography.labelSmall)
                        Text(
                            stringResource(syntax),
                            color = PT.FgText,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PT.Link.copy(alpha = 0.14f))
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.markdown_help_close), color = PT.Link) }
        },
    )
}
