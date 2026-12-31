package app.pleromastisk.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pleromastisk.R
import app.pleromastisk.data.PollDraft
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal val PollDraftSaver = Saver<PollDraft, String>({ Json.encodeToString(it) }, { Json.decodeFromString(it) })

private const val Minute = 60
private const val Hour = 60 * Minute
private const val Day = 24 * Hour

/** Varighetene man kan velge (sekunder); alle er innenfor grensene til Mastodon (5 minutter til en måned). */
private val Durations = listOf(5 * Minute, 30 * Minute, Hour, 6 * Hour, 12 * Hour, Day, 3 * Day, 7 * Day, 14 * Day)

@Composable
private fun durationLabel(seconds: Int): String = when {
    seconds >= Day -> pluralStringResource(R.plurals.poll_days, seconds / Day, seconds / Day)
    seconds >= Hour -> pluralStringResource(R.plurals.poll_hours, seconds / Hour, seconds / Hour)
    else -> pluralStringResource(R.plurals.poll_minutes, seconds / Minute, seconds / Minute)
}

/** Svaralternativer, varighet og flervalg for en ny avstemning. Grensene kommer fra instansen. */
@Composable
internal fun PollEditor(poll: PollDraft, maxOptions: Int, maxChars: Int, onChange: (PollDraft) -> Unit) {
    var durationMenu by remember { mutableStateOf(false) }
    Panel {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.poll_title), color = PT.TopBarText, fontWeight = FontWeight.Bold)
            poll.options.forEachIndexed { i, option ->
                OutlinedTextField(
                    value = option,
                    onValueChange = { v ->
                        onChange(poll.copy(options = poll.options.toMutableList().also { it[i] = v.take(maxChars) }))
                    },
                    label = { Text(stringResource(R.string.poll_option, i + 1)) },
                    trailingIcon = if (poll.options.size > PollDraft.MIN_OPTIONS) {
                        {
                            IconButton(onClick = { onChange(poll.copy(options = poll.options.filterIndexed { j, _ -> j != i })) }) {
                                Icon(Icons.Filled.Close, stringResource(R.string.poll_option_remove, i + 1), tint = PT.Link)
                            }
                        }
                    } else null,
                    singleLine = true, shape = RectangleShape, colors = ptFieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (poll.hasDuplicates) Text(stringResource(R.string.poll_duplicates), color = PT.Orange, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PButton(
                    stringResource(R.string.poll_option_add), { onChange(poll.copy(options = poll.options + "")) },
                    Modifier.weight(1f), enabled = poll.options.size < maxOptions,
                )
                Box(Modifier.weight(1f)) {
                    PButton(
                        stringResource(R.string.poll_duration, durationLabel(poll.seconds)), { durationMenu = true },
                        Modifier.fillMaxWidth(),
                    )
                    DropdownMenu(durationMenu, { durationMenu = false }, Modifier.border(1.dp, PT.Border)) {
                        Durations.forEach { d ->
                            val selected = d == poll.seconds
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        durationLabel(d), color = if (selected) PT.TopBarText else PT.FgText,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                onClick = { durationMenu = false; onChange(poll.copy(seconds = d)) },
                            )
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    .toggleable(poll.multiple, role = Role.Checkbox) { onChange(poll.copy(multiple = it)) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Checkbox(
                    checked = poll.multiple, onCheckedChange = null,
                    colors = CheckboxDefaults.colors(checkedColor = PT.Link, uncheckedColor = PT.Link, checkmarkColor = PT.Fg),
                )
                Text(stringResource(R.string.poll_multiple), color = PT.Text)
            }
        }
    }
}
