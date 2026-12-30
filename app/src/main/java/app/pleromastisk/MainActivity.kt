package app.pleromastisk

import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.core.content.IntentCompat
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import app.pleromastisk.ui.AppTheme
import app.pleromastisk.ui.FontSize
import app.pleromastisk.ui.PT
import app.pleromastisk.ui.PendingCompose
import app.pleromastisk.ui.PendingNotifications
import app.pleromastisk.ui.PendingShare
import app.pleromastisk.ui.SharedContent
import app.pleromastisk.ui.PleromastiskRoot
import app.pleromastisk.ui.PleromastiskTheme
import app.pleromastisk.vm.AuthViewModel

class MainActivity : ComponentActivity() {
    private val auth: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Først: snarveien kan bytte bruker, og da skal den brukerens tema brukes
        if (savedInstanceState == null) handle(intent)
        PT.choice = Graph.store.activeTheme ?: AppTheme.AUTO
        PT.systemDark = isNightMode()
        PT.fontSize = FontSize.fromId(Graph.store.fontSize)
        PT.showBackground = Graph.store.activeShowBackground
        PT.expandWarnings = Graph.store.expandWarnings
        PT.showSensitive = Graph.store.showSensitive

        setContent {
            // Følger telefonens lyse/mørke modus når temaet er «Automatisk»
            PT.systemDark = isSystemInDarkTheme()
            // Lyst tema: mørke ikoner i status- og navigasjonslinjen
            val light = PT.theme.colors.light
            LaunchedEffect(light) {
                val style = if (light) {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            PleromastiskTheme {
                Box(Modifier.fillMaxSize().background(PT.Bg)) {
                    if (PT.showBackground) {
                        // Bakgrunnsbildet. Forskjøvet mot høyre slik at fjelltoppen vises i stående format.
                        Image(
                            painter = painterResource(R.drawable.bakgrunn),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = BiasAlignment(horizontalBias = 0.5f, verticalBias = 0f),
                            modifier = Modifier.fillMaxSize(),
                        )
                        // Slør i temaets farge, så teksten alltid er lesbar
                        Box(Modifier.fillMaxSize().background(PT.Overlay))
                    }
                    PleromastiskRoot(auth)
                }
            }
        }
    }

    private fun isNightMode(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    /** Ved oppstart, og når appen hentes fram igjen etter mer enn et døgn: se etter ny versjon. */
    override fun onStart() {
        super.onStart()
        lifecycleScope.launch { Graph.updates.checkIfDue() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND || intent?.action == Intent.ACTION_SEND_MULTIPLE) {
            // Delt fra en annen app: åpne skriveskjermen for den aktive brukeren med innholdet
            readShare(intent)?.let {
                PendingShare.content.value = it
                PendingCompose.diary = false
                PendingCompose.requested.value = PendingCompose.ANY
            }
            return
        }
        if (intent?.action == ACTION_COMPOSE) {
            // Snarveien for en bestemt bruker: bytt til den brukeren først
            val key = intent.getStringExtra(Shortcuts.EXTRA_ACCOUNT)
                ?.takeIf { k -> Graph.store.accounts.any { it.key == k } }
            if (key != null) auth.switchTo(key)
            PendingCompose.diary = intent.getBooleanExtra(DiaryReminder.EXTRA_DIARY, false)
            PendingCompose.requested.value = key ?: PendingCompose.ANY
        }
        if (intent?.action == ACTION_NOTIFICATIONS) {
            // Trykk på timesoppsummeringen: bytt til brukeren den gjelder, og vis varslene
            val key = intent.getStringExtra(Shortcuts.EXTRA_ACCOUNT)
                ?.takeIf { k -> Graph.store.accounts.any { it.key == k } }
            if (key != null) auth.switchTo(key)
            PendingNotifications.requested.value = key ?: PendingCompose.ANY
        }
        intent?.data?.let { auth.handleRedirect(it) }
    }

    /** Tekst (med eventuelt emne, f.eks. tittelen på en artikkel) og bilder/video fra dele-knappen. */
    private fun readShare(intent: Intent): SharedContent? {
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
        val body = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val text = when {
            subject.isBlank() -> body
            body.isBlank() -> subject
            body.contains(subject) -> body
            else -> "$subject\n$body"
        }
        val streams: List<Uri> = if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        } else {
            listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
        }
        val media = streams.filter { uri ->
            val type = contentResolver.getType(uri) ?: intent.type.orEmpty()
            type.startsWith("image/") || type.startsWith("video/")
        }
        if (text.isBlank() && media.isEmpty()) return null
        return SharedContent(text, media)
    }

    companion object {
        /** Snarveiene «Nytt innlegg» på app-ikonet (se [Shortcuts]). */
        const val ACTION_COMPOSE = "app.feditastic.action.COMPOSE"

        /** Trykk på timesoppsummeringen av varsler (se [NotificationDigest]). */
        const val ACTION_NOTIFICATIONS = "app.feditastic.action.NOTIFICATIONS"
    }
}
