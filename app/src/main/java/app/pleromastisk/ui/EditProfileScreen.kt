package app.pleromastisk.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pleromastisk.Graph
import app.pleromastisk.R
import app.pleromastisk.data.Account
import app.pleromastisk.vm.EditField
import app.pleromastisk.vm.EditProfileViewModel
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import app.pleromastisk.data.Emoji
import coil.compose.AsyncImage

/** «Rediger profil»: visningsnavn, bio, profilbilde og toppbilde. */
@Composable
fun EditProfileScreen(
    vm: EditProfileViewModel,
    onSaved: (Account) -> Unit,
    onClose: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.saved) { state.saved?.let(onSaved) }

    val leave = { if (state.dirty) confirmDiscard = true else onClose() }
    BackHandler(onBack = leave)

    // Emoji-velgeren hører til ett tekstfelt om gangen; tilbake-knappen lukker den først
    val keyboard = LocalSoftwareKeyboardController.current
    var emoji by remember { mutableStateOf<EmojiTarget?>(null) }
    BackHandler(enabled = emoji != null) { emoji = null }
    val emojiHost = EmojiHost(
        activeId = emoji?.id,
        toggle = { target ->
            emoji = if (emoji?.id == target.id) null else target
            if (emoji != null) keyboard?.hide()
        },
        close = { emoji = null },
    )

    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { vm.setAvatar(it) }
    val pickHeader = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { vm.setHeader(it) }
    val imagesOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            modifier = Modifier.border(1.dp, PT.Border),
            containerColor = PT.Fg,
            title = { Text(stringResource(R.string.edit_profile_discard_title), color = PT.TopBarText, fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.edit_profile_discard_text), color = PT.FgText) },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; onClose() }) {
                    Text(stringResource(R.string.edit_profile_discard), color = PT.Link)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text(stringResource(R.string.edit_profile_keep), color = PT.Link)
                }
            },
        )
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.fillMaxWidth().background(PT.TopBar).statusBarsPadding()) {
            Text(
                stringResource(R.string.edit_profile),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                color = PT.TopBarText, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
            )
            HorizontalDivider(color = PT.Border)
        }

        val original = state.original
        // Pixelfed avviser (422) visningsnavn over 30 og bio over 200 tegn
        val pixelfed = Graph.store.isPixelfed
        val nameLimit = if (pixelfed) PIXELFED_NAME_LIMIT else null
        val noteLimit = if (pixelfed) PIXELFED_NOTE_LIMIT else null
        val overLimit = (nameLimit != null && state.displayName.length > nameLimit) ||
            (noteLimit != null && state.note.length > noteLimit)
        if (state.loading || original == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (state.loading) CircularProgressIndicator(color = PT.Link, strokeWidth = 2.dp, modifier = Modifier.size(32.dp))
            }
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(8.dp)) {
                // Alt i ett panel, som på profilsiden, så teksten ikke står rett på bakgrunnsbildet
                Panel {
                    // Toppbilde med profilbildet over nedre kant. Trykk for å bytte.
                    // Pixelfed har ikke toppbilder (tar bare imot profilbilde): da vises bare profilbildet.
                    val headerSupported = !pixelfed
                    Box(Modifier.fillMaxWidth().height(if (headerSupported) 176.dp else 112.dp)) {
                        val changeHeader = stringResource(R.string.edit_profile_change_header)
                        if (headerSupported) Box(
                            Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .background(PT.Bg)
                                .clickable(onClickLabel = changeHeader) { pickHeader.launch(imagesOnly) },
                        ) {
                            AsyncImage(
                                model = state.header ?: original.header.takeIf { original.hasHeader },
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            CameraBadge(changeHeader, Modifier.align(Alignment.TopEnd))
                        }
                        if (headerSupported) HorizontalDivider(color = PT.Border, modifier = Modifier.padding(top = 132.dp))
                        val changeAvatar = stringResource(R.string.edit_profile_change_avatar)
                        Box(
                            Modifier
                                .align(Alignment.BottomStart)
                                .offset(x = 12.dp)
                                .size(88.dp)
                                .background(PT.Fg)
                                .border(1.dp, PT.Border)
                                .clickable(onClickLabel = changeAvatar) { pickAvatar.launch(imagesOnly) },
                        ) {
                            AsyncImage(
                                model = state.avatar ?: original.avatar,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            CameraBadge(changeAvatar, Modifier.align(Alignment.BottomEnd))
                        }
                        // Hjelpeteksten ved siden av profilbildet, under toppbildet
                        Text(
                            stringResource(R.string.edit_profile_image_hint),
                            color = PT.Muted, style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 112.dp, end = 12.dp, bottom = 12.dp),
                        )
                    }
                    Column(
                        Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        EmojiTextField(
                            state.displayName, vm::setDisplayName,
                            label = stringResource(R.string.edit_profile_display_name),
                            id = "display_name", host = emojiHost,
                            capitalization = KeyboardCapitalization.Words,
                        )
                        Counter(state.displayName.length, nameLimit)
                        EmojiTextField(
                            state.note, vm::setNote,
                            label = stringResource(R.string.edit_profile_bio),
                            id = "note", host = emojiHost,
                            singleLine = false, minHeight = 140.dp,
                        )
                        Counter(state.note.length, noteLimit)
                        SwitchRow(
                            title = stringResource(if (pixelfed) R.string.edit_profile_private else R.string.edit_profile_locked),
                            description = stringResource(
                                if (pixelfed) R.string.edit_profile_private_desc else R.string.edit_profile_locked_desc,
                            ),
                            checked = state.locked,
                            onChange = vm::setLocked,
                        )
                        Spacer(Modifier.height(8.dp))
                        // Pixelfed har ikke profilfelt
                        if (!pixelfed) FieldsEditor(
                            fields = state.fields,
                            maxFields = state.maxFields,
                            emojiHost = emojiHost,
                            onName = vm::setFieldName,
                            onValue = vm::setFieldValue,
                            // Endres rekkefølgen, peker velgeren ellers på feil felt
                            onAdd = vm::addField,
                            onRemove = { emojiHost.close(); vm.removeField(it) },
                            onMove = { i, d -> emojiHost.close(); vm.moveField(i, d) },
                        )
                    }
                }
            }
        }

        emoji?.let { target -> EmojiPicker(onPick = target.insert) }

        Column(Modifier.fillMaxWidth().background(PT.Fg).navigationBarsPadding()) {
            HorizontalDivider(color = PT.Border)
            Row(
                Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PButton(stringResource(R.string.cancel), leave, Modifier.weight(1f), enabled = !state.saving)
                PButton(
                    stringResource(if (state.saving) R.string.edit_profile_saving else R.string.edit_profile_save),
                    vm::save, Modifier.weight(1f),
                    enabled = state.dirty && !state.saving && !overLimit, filled = true,
                )
            }
        }
    }
}

/** Profilfeltene: ett innrammet kort per felt med navn og innhold, og knapp for å legge til flere. */
@Composable
private fun FieldsEditor(
    fields: List<EditField>,
    maxFields: Int,
    emojiHost: EmojiHost,
    onName: (Int, String) -> Unit,
    onValue: (Int, String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.edit_profile_fields),
                color = PT.Text, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(R.string.edit_profile_fields_count, fields.size, maxFields),
                color = PT.Muted, style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(
            stringResource(R.string.edit_profile_fields_hint),
            color = PT.Muted, style = MaterialTheme.typography.bodySmall,
        )
        fields.forEachIndexed { i, f ->
            Column(
                Modifier.fillMaxWidth().border(1.dp, PT.Border.copy(alpha = 0.6f)).padding(start = 8.dp, end = 4.dp, bottom = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.edit_profile_field_number, i + 1),
                        color = PT.Muted, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onMove(i, -1) }, enabled = i > 0) {
                        Icon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.edit_profile_field_up), tint = if (i > 0) PT.Link else PT.Muted.copy(alpha = 0.4f))
                    }
                    IconButton(onClick = { onMove(i, 1) }, enabled = i < fields.lastIndex) {
                        Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.edit_profile_field_down), tint = if (i < fields.lastIndex) PT.Link else PT.Muted.copy(alpha = 0.4f))
                    }
                    IconButton(onClick = { onRemove(i) }) {
                        Icon(Icons.Filled.Delete, stringResource(R.string.edit_profile_field_remove), tint = PT.Link)
                    }
                }
                Column(Modifier.padding(end = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EmojiTextField(
                        f.name, { onName(i, it) },
                        label = stringResource(R.string.edit_profile_field_name),
                        id = "field_${i}_name", host = emojiHost,
                    )
                    EmojiTextField(
                        f.value, { onValue(i, it) },
                        label = stringResource(R.string.edit_profile_field_value),
                        id = "field_${i}_value", host = emojiHost,
                        capitalization = KeyboardCapitalization.None,
                    )
                }
            }
        }
        if (fields.size < maxFields) {
            PButton(
                stringResource(R.string.edit_profile_field_add), onAdd,
                Modifier.fillMaxWidth(), icon = Icons.Filled.Add,
            )
        }
    }
}

/** Tekstfeltet emoji-velgeren skal sette inn i. */
private class EmojiTarget(val id: String, val insert: (Emoji) -> Unit)

/** Hvilket felt som har velgeren åpen, og hvordan den åpnes og lukkes. */
private class EmojiHost(val activeId: String?, val toggle: (EmojiTarget) -> Unit, val close: () -> Unit)

/**
 * Tekstfelt med et svakt smilefjes nede i høyre hjørne som åpner instansens egne emojier.
 * Feltet holder selv på markøren, så emojien havner der brukeren sist skrev.
 */
@Composable
private fun EmojiTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    id: String,
    host: EmojiHost,
    singleLine: Boolean = true,
    minHeight: Dp = 0.dp,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
) {
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    // Teksten kan endres utenfra (f.eks. når felt flyttes); da følger feltet etter
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    Box(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = field,
            onValueChange = { field = it; if (it.text != value) onValueChange(it.text) },
            label = { Text(label) },
            singleLine = singleLine, shape = RectangleShape, colors = ptFieldColors(),
            keyboardOptions = KeyboardOptions(capitalization = capitalization),
            // Holder av plass til høyre, så teksten ikke havner under smilefjeset
            trailingIcon = { Spacer(Modifier.size(24.dp)) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .onFocusChanged { if (it.isFocused) host.close() },
        )
        val active = host.activeId == id
        IconButton(
            onClick = {
                host.toggle(EmojiTarget(id) { e ->
                    field = field.withEmoji(e)
                    onValueChange(field.text)
                })
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp, bottom = 2.dp).size(40.dp),
        ) {
            Icon(
                Icons.Outlined.EmojiEmotions,
                contentDescription = stringResource(R.string.compose_emoji),
                tint = if (active) PT.Link else PT.Muted.copy(alpha = 0.55f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** Tegnteller under et tekstfelt, helt til høyre. */
@Composable
private fun Counter(n: Int, limit: Int? = null) {
    val over = limit != null && n > limit
    Text(
        if (limit != null) "$n / $limit" else n.toString(),
        color = if (over) PT.Orange else PT.Muted,
        fontWeight = if (over) FontWeight.Bold else FontWeight.Normal,
        textAlign = TextAlign.End,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.fillMaxWidth().padding(end = 16.dp),
    )
}

private const val PIXELFED_NAME_LIMIT = 30
private const val PIXELFED_NOTE_LIMIT = 200

/** Lite kameramerke i hjørnet av et bilde som kan byttes. */
@Composable
private fun CameraBadge(description: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .padding(4.dp)
            .background(PT.Fg.copy(alpha = 0.85f))
            .border(1.dp, PT.Border)
            .padding(4.dp),
    ) {
        Icon(Icons.Filled.PhotoCamera, contentDescription = description, tint = PT.Link, modifier = Modifier.size(18.dp))
    }
}
