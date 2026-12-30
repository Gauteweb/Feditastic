package app.pleromastisk.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pleromastisk.R

private class HelpTopic(val icon: ImageVector, @StringRes val title: Int, @StringRes val text: Int)

/** Fanene i samme rekkefølge som i bunnmenyen, og så det som er felles. */
private fun helpTopics(pixelfed: Boolean): List<HelpTopic> = if (pixelfed) {
    listOf(
        HelpTopic(Icons.Filled.Image, R.string.nav_media, R.string.help_pf_media),
        HelpTopic(Icons.Filled.Explore, R.string.nav_discover, R.string.help_pf_discover),
        HelpTopic(Icons.Filled.Notifications, R.string.nav_notifications, R.string.help_notifications),
        HelpTopic(Icons.Filled.Search, R.string.nav_search, R.string.help_search),
        HelpTopic(Icons.Filled.Edit, R.string.nav_compose, R.string.help_pf_compose),
        HelpTopic(Icons.Filled.Person, R.string.nav_profile, R.string.help_pf_profile),
        HelpTopic(Icons.AutoMirrored.Filled.Reply, R.string.help_posts_title, R.string.help_posts),
        HelpTopic(Icons.Filled.Settings, R.string.settings_title, R.string.help_settings),
        HelpTopic(Icons.Filled.TouchApp, R.string.help_tips_title, R.string.help_tips),
    )
} else {
    listOf(
        HelpTopic(Icons.Filled.Home, R.string.nav_home, R.string.help_home),
        HelpTopic(Icons.Filled.Tag, R.string.menu_tags_feed, R.string.help_tags),
        HelpTopic(Icons.Filled.Notifications, R.string.nav_notifications, R.string.help_notifications),
        HelpTopic(Icons.Filled.Search, R.string.nav_search, R.string.help_search),
        HelpTopic(Icons.Filled.Edit, R.string.nav_compose, R.string.help_compose),
        HelpTopic(Icons.Filled.Person, R.string.nav_profile, R.string.help_profile),
        HelpTopic(Icons.AutoMirrored.Filled.Reply, R.string.help_posts_title, R.string.help_posts),
        HelpTopic(Icons.AutoMirrored.Filled.Chat, R.string.title_chat, R.string.help_chat),
        HelpTopic(Icons.Filled.Settings, R.string.settings_title, R.string.help_settings),
        HelpTopic(Icons.Filled.TouchApp, R.string.help_tips_title, R.string.help_tips),
    )
}

/** Hjelp: kort om appen og hva som finnes i hver fane. Pixelfed har andre faner og egne tekster. */
@Composable
fun HelpScreen(pixelfed: Boolean) {
    // Dobbelttrykk på toppfeltet ruller til toppen, som ellers i appen
    val scroll = rememberScrollState()
    val scrollToTop = LocalScrollToTop.current
    LaunchedEffect(scrollToTop) { scrollToTop.collect { scroll.animateScrollTo(0) } }

    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Panel {
            Text(
                stringResource(if (pixelfed) R.string.help_pf_intro else R.string.help_intro),
                Modifier.padding(14.dp), color = PT.Text,
            )
        }
        helpTopics(pixelfed).forEach { topic ->
            Panel {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(topic.icon, null, tint = PT.Link, modifier = Modifier.size(24.dp))
                        Text(
                            stringResource(topic.title), Modifier.semantics { heading() },
                            color = PT.TopBarText, fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Text(stringResource(topic.text), color = PT.Text)
                }
            }
        }
    }
}
