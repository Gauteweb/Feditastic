package app.pleromastisk.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pleromastisk.Graph
import app.pleromastisk.R
import app.pleromastisk.data.Account
import app.pleromastisk.userMessage
import app.pleromastisk.vm.AccountsViewModel
import app.pleromastisk.vm.HiddenAccountsViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

enum class ModerationKind { MUTE, BLOCK, REPORT }

/** Pixelfed krever én av disse grunnene; de andre plattformene tar bare en kommentar. */
private val PixelfedReasons = listOf(
    "spam" to R.string.report_spam,
    "scam" to R.string.report_scam,
    "abusive" to R.string.report_abusive,
    "sensitive" to R.string.report_sensitive,
    "violence" to R.string.report_violence,
    "underage" to R.string.report_underage,
    "impersonation" to R.string.report_impersonation,
    "copyright" to R.string.report_copyright,
    "terrorism" to R.string.report_terrorism,
)

/**
 * Bekreftelse før [account] dempes, blokkeres eller rapporteres (eventuelt for innlegget [statusId]).
 * Dialogen blir stående til tjeneren har svart, så en feil ikke går brukeren forbi.
 */
@Composable
fun ModerationDialog(kind: ModerationKind, account: Account, statusId: String?, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val pixelfed = Graph.store.isPixelfed
    val handle = "@" + account.acct
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var comment by rememberSaveable { mutableStateOf("") }
    var forward by rememberSaveable { mutableStateOf(false) }
    var reason by rememberSaveable { mutableStateOf<String?>(null) }
    val limit = if (pixelfed) 255 else 1000
    val report = kind == ModerationKind.REPORT

    fun run() {
        busy = true
        error = null
        scope.launch {
            try {
                when (kind) {
                    ModerationKind.MUTE -> Graph.api.mute(account.id, true)
                    ModerationKind.BLOCK -> Graph.api.block(account.id, true)
                    ModerationKind.REPORT ->
                        if (pixelfed) Graph.api.reportPixelfed(account.id, statusId, reason.orEmpty(), comment.trim())
                        else Graph.api.report(account.id, statusId, comment.trim(), forward)
                }
                Graph.toast(
                    when (kind) {
                        ModerationKind.MUTE -> Graph.str(R.string.muted_toast, handle)
                        ModerationKind.BLOCK -> Graph.str(R.string.blocked_toast, handle)
                        ModerationKind.REPORT -> Graph.str(R.string.reported_toast)
                    },
                )
                onDismiss()
                if (!report) Graph.accountHidden.tryEmit(account.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.userMessage()
            } finally {
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        modifier = Modifier.border(1.dp, PT.Border),
        containerColor = PT.Fg,
        title = {
            Text(
                stringResource(
                    when (kind) {
                        ModerationKind.MUTE -> R.string.mute_title
                        ModerationKind.BLOCK -> R.string.block_title
                        ModerationKind.REPORT -> R.string.report_title
                    },
                    handle,
                ),
                color = PT.TopBarText, fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(
                        when {
                            kind == ModerationKind.MUTE -> R.string.mute_text
                            kind == ModerationKind.BLOCK -> R.string.block_text
                            statusId != null -> R.string.report_text_post
                            else -> R.string.report_text_user
                        },
                    ),
                    color = PT.Text,
                )
                if (report) {
                    if (pixelfed) {
                        Column {
                            PixelfedReasons.forEach { (value, label) ->
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 44.dp)
                                        .selectable(reason == value, role = Role.RadioButton) { reason = value },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    RadioButton(
                                        selected = reason == value, onClick = null,
                                        colors = RadioButtonDefaults.colors(selectedColor = PT.Link, unselectedColor = PT.Link),
                                    )
                                    Text(stringResource(label), color = PT.Text)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = comment, onValueChange = { comment = it.take(limit) },
                        label = { Text(stringResource(R.string.report_comment)) },
                        minLines = 3, maxLines = 6, shape = RectangleShape, colors = ptFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // Kontoen hører til på en annen instans: la brukeren velge om den også skal få beskjed
                    if (!pixelfed && '@' in account.acct) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp)
                                .toggleable(forward, role = Role.Checkbox) { forward = it },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Checkbox(
                                checked = forward, onCheckedChange = null,
                                colors = CheckboxDefaults.colors(checkedColor = PT.Link, uncheckedColor = PT.Link, checkmarkColor = PT.Fg),
                            )
                            Text(stringResource(R.string.report_forward, account.acct.substringAfterLast('@')), color = PT.Text)
                        }
                    }
                }
                error?.let { Text(it, color = PT.Orange) }
            }
        },
        confirmButton = {
            TextButton(onClick = ::run, enabled = !busy && (!report || !pixelfed || reason != null)) {
                Text(
                    stringResource(
                        when (kind) {
                            ModerationKind.MUTE -> R.string.action_mute
                            ModerationKind.BLOCK -> R.string.action_block
                            ModerationKind.REPORT -> R.string.report_send
                        },
                    ),
                    color = if (busy || (report && pixelfed && reason == null)) PT.Muted else PT.Orange,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.cancel), color = PT.Link) }
        },
    )
}

/** Listen over dempede eller blokkerte brukere, med knapp for å oppheve. */
@Composable
fun HiddenAccountsScreen(vm: HiddenAccountsViewModel, onOpenProfile: (Account) -> Unit) {
    // Hentes på nytt hver gang siden vises, i tilfelle noe ble opphevet på en profil
    LaunchedEffect(vm) { vm.refresh() }
    AccountsList(vm, if (vm.blocks) R.string.blocked_empty else R.string.muted_empty, onOpenProfile) { a ->
        PButton(stringResource(R.string.hidden_undo), { vm.undo(a) })
    }
}

/** De som følger en konto, eller dem den følger. */
@Composable
fun FollowsScreen(vm: AccountsViewModel, onOpenProfile: (Account) -> Unit) {
    LaunchedEffect(vm) { vm.ensureLoaded() }
    AccountsList(vm, R.string.follows_empty, onOpenProfile)
}

/** Kontoer med bilde og navn, og eventuelt en knapp ([trailing]) til høyre. */
@Composable
private fun AccountsList(
    vm: AccountsViewModel,
    emptyText: Int,
    onOpenProfile: (Account) -> Unit,
    trailing: @Composable (Account) -> Unit = {},
) {
    val items by vm.items.collectAsStateWithLifecycle()
    val paging by vm.paging.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    ScrollToTopOnRequest(listState)

    LazyColumn(
        Modifier.fillMaxSize(), state = listState,
        contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items, key = { it.id }) { a ->
            Panel(Modifier.clickable { onOpenProfile(a) }) {
                Row(
                    Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Avatar(a.avatar, 40)
                    Column(Modifier.weight(1f)) {
                        EmojiText(a.name, a.emojis, color = PT.Text, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("@" + a.acct, color = PT.Muted, fontSize = 13.sp, maxLines = 1)
                    }
                    trailing(a)
                }
            }
        }
        val error = paging.error
        when {
            paging.refreshing && items.isEmpty() || paging.loading -> item { LoadingRow() }
            error != null -> item { ErrorPanel(error, onRetry = { if (items.isEmpty()) vm.refresh() else vm.loadMore() }) }
            items.isEmpty() -> item {
                Panel {
                    Text(
                        stringResource(emptyText),
                        Modifier.padding(14.dp), color = PT.Text,
                    )
                }
            }
            !paging.endReached -> item(key = "more_${items.size}") {
                LaunchedEffect(Unit) { vm.loadMore() }
                LoadingRow()
            }
        }
    }
}
