package app.pleromastisk.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.pleromastisk.DiaryReminder
import app.pleromastisk.Graph
import app.pleromastisk.NotificationDigest
import app.pleromastisk.R
import app.pleromastisk.cleanTag
import app.pleromastisk.data.SavedAccount
import java.util.Calendar

/**
 * Innstillinger: timesoppsummeringen (felles for alle brukere), dagbokpåminnelsen (for [account]),
 * innholdsvarsler (felles) og utseendet.
 * Valgene lagres med en gang.
 */
@Composable
fun SettingsScreen(account: SavedAccount, onOpenMuted: () -> Unit, onOpenBlocked: () -> Unit) {
    val context = LocalContext.current
    var digestOn by remember { mutableStateOf(NotificationDigest.isEnabled(context)) }
    var diaryOn by remember { mutableStateOf(account.diaryOn) }
    var minute by remember { mutableIntStateOf(account.diaryMinute) }
    var diaryVisibility by remember { mutableStateOf(account.diaryVisibility) }
    var diaryTag by remember { mutableStateOf(account.diaryTag) }
    var visMenu by remember { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }

    // Sjekkes på nytt når man kommer tilbake fra telefonens innstillinger
    fun allowed() = NotificationManagerCompat.from(context).areNotificationsEnabled()
    var notificationsAllowed by remember { mutableStateOf(allowed()) }
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = allowed()
        onPauseOrDispose { }
    }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsAllowed = allowed()
    }
    fun askIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && !allowed()) askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // Dobbelttrykk på toppfeltet ruller til toppen, som ellers i appen
    val scroll = rememberScrollState()
    val scrollToTop = LocalScrollToTop.current
    LaunchedEffect(scrollToTop) { scrollToTop.collect { scroll.animateScrollTo(0) } }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(scroll).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Panel {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SwitchRow(
                    title = stringResource(R.string.digest_channel),
                    description = stringResource(R.string.settings_digest_desc),
                    checked = digestOn,
                ) { on ->
                    digestOn = on
                    NotificationDigest.setEnabled(context, on)
                    if (on) askIfNeeded()
                }
                SwitchRow(
                    title = stringResource(R.string.diary_channel),
                    description = stringResource(R.string.settings_diary_desc, "@" + account.handle),
                    checked = diaryOn,
                ) { on ->
                    diaryOn = on
                    DiaryReminder.configure(context, account.key, on, minute)
                    if (on) askIfNeeded()
                }
                if (diaryOn) {
                    val time = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, minute / 60)
                        set(Calendar.MINUTE, minute % 60)
                    }.time
                    ValueRow(stringResource(R.string.settings_diary_time), DateFormat.getTimeFormat(context).format(time)) {
                        pickTime = true
                    }
                    Box {
                        ValueRow(stringResource(R.string.visibility), visibilityLabel(diaryVisibility)) { visMenu = true }
                        DropdownMenu(expanded = visMenu, onDismissRequest = { visMenu = false }) {
                            Visibilities.filter { account.isPixelfed != true || it != "direct" }.forEach { v ->
                                DropdownMenuItem(
                                    text = { Text(visibilityLabel(v)) },
                                    leadingIcon = { Icon(visibilityIcon(v), null) },
                                    onClick = {
                                        visMenu = false
                                        diaryVisibility = v
                                        Graph.store.updateAccount(account.key) { it.copy(diaryVisibility = v) }
                                    },
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = diaryTag,
                        onValueChange = {
                            diaryTag = cleanTag(it)
                            DiaryReminder.setTag(account.key, diaryTag)
                        },
                        label = { Text(stringResource(R.string.settings_diary_tag)) },
                        prefix = { Text("#", color = PT.Text) },
                        supportingText = { Text(stringResource(R.string.settings_diary_tag_desc), color = PT.Text) },
                        singleLine = true, shape = RectangleShape, colors = ptFieldColors(),
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (!notificationsAllowed && (digestOn || diaryOn)) {
                    Column {
                        Text(stringResource(R.string.settings_notifications_off), color = PT.Text)
                        TextButton(onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                            )
                        }) {
                            Text(stringResource(R.string.settings_notifications_open), color = PT.Link)
                        }
                    }
                }
            }
        }
        Panel {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SwitchRow(
                    title = stringResource(R.string.settings_cw_text),
                    description = stringResource(R.string.settings_cw_text_desc),
                    checked = PT.expandWarnings,
                ) { PT.expandWarnings = it; Graph.store.expandWarnings = it }
                SwitchRow(
                    title = stringResource(R.string.settings_cw_media),
                    description = stringResource(R.string.settings_cw_media_desc),
                    checked = PT.showSensitive,
                ) { PT.showSensitive = it; Graph.store.showSensitive = it }
            }
        }
        Panel {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ValueRow(stringResource(R.string.muted_title), "›", onOpenMuted)
                ValueRow(stringResource(R.string.blocked_title), "›", onOpenBlocked)
            }
        }
        Panel {
            Column(Modifier.padding(14.dp)) { ThemeSettings() }
        }
    }

    if (pickTime) {
        DiaryTimeDialog(
            minute = minute,
            onPick = {
                pickTime = false
                minute = it
                DiaryReminder.configure(context, account.key, diaryOn, it)
            },
            onDismiss = { pickTime = false },
        )
    }
}

/** En innstilling med gjeldende verdi til høyre; trykk for å endre den. */
@Composable
private fun ValueRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.dp, PT.Border)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = PT.Text, modifier = Modifier.weight(1f))
        Text(value, color = PT.Link, fontWeight = FontWeight.Bold)
    }
}

/** Overskrift og forklaring med bryter; hele raden kan trykkes på. */
@Composable
internal fun SwitchRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = PT.TopBarText, fontWeight = FontWeight.Bold)
            Text(description, color = PT.Text, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PT.Fg,
                checkedTrackColor = PT.Link,
                checkedBorderColor = PT.Link,
                uncheckedThumbColor = PT.Text,
                uncheckedTrackColor = PT.Bg,
                uncheckedBorderColor = PT.Text,
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiaryTimeDialog(minute: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initialHour = minute / 60, initialMinute = minute % 60)
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, PT.Border),
        containerColor = PT.Fg,
        title = {
            Text(stringResource(R.string.settings_diary_time), color = PT.TopBarText, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                TimePicker(
                    state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = PT.Bg,
                        clockDialSelectedContentColor = PT.Fg,
                        clockDialUnselectedContentColor = PT.Text,
                        selectorColor = PT.Link,
                        periodSelectorBorderColor = PT.Border,
                        periodSelectorSelectedContainerColor = PT.Link,
                        periodSelectorUnselectedContainerColor = PT.Bg,
                        periodSelectorSelectedContentColor = PT.Fg,
                        periodSelectorUnselectedContentColor = PT.Text,
                        timeSelectorSelectedContainerColor = PT.Link,
                        timeSelectorUnselectedContainerColor = PT.Bg,
                        timeSelectorSelectedContentColor = PT.Fg,
                        timeSelectorUnselectedContentColor = PT.Text,
                    ),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) {
                Text(stringResource(R.string.settings_time_ok), color = PT.Link)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = PT.Link) }
        },
    )
}
