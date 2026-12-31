package app.pleromastisk.ui

import app.pleromastisk.vm.AccountsViewModel
import app.pleromastisk.vm.HiddenAccountsViewModel
import app.pleromastisk.vm.SavedPostsViewModel
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import app.pleromastisk.NotificationDigest
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.pleromastisk.Graph
import app.pleromastisk.R
import app.pleromastisk.data.FeedPosition
import app.pleromastisk.data.MastoList
import app.pleromastisk.data.MediaAttachment
import app.pleromastisk.data.Status
import app.pleromastisk.data.TimelineKind
import app.pleromastisk.vm.DiscoverViewModel
import app.pleromastisk.vm.AccountViewModel
import app.pleromastisk.vm.EditProfileViewModel
import app.pleromastisk.vm.AuthState
import app.pleromastisk.vm.AuthViewModel
import app.pleromastisk.vm.ListTimelineViewModel
import app.pleromastisk.vm.ListsViewModel
import app.pleromastisk.vm.MediaFeedViewModel
import app.pleromastisk.vm.NotificationsViewModel
import app.pleromastisk.vm.SearchViewModel
import app.pleromastisk.vm.TagViewModel
import app.pleromastisk.vm.TagsFeedViewModel
import app.pleromastisk.vm.PagedStatusViewModel
import app.pleromastisk.vm.StatusListViewModel
import app.pleromastisk.vm.ThreadViewModel
import app.pleromastisk.vm.TimelineViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val HOME = "home"
/** Spesialverdier for «valgt feed» i Hjem og Bilder (kolliderer ikke med liste-ID-er). */
private const val LOCAL_FEED = "__local__"
private const val FEDERATED_FEED = "__federated__"
/** Den samlede emneknagg-feeden (emneknaggene brukeren har lagt til med +). */
private const val TAGS_FEED = "__tags__"
/** «Bilder og video» i Hjem (ikke Pixelfed): hjemmetidslinjen med fokus på bilder og video. */
private const val MEDIA_FEED = "__media__"
private const val MEDIA = "media"
/** Emneknagg-fanen i bunnmenyen (ikke Pixelfed; der er emneknaggene et valg i «Bilder»). */
private const val TAGS = "tags"
private const val DISCOVER = "discover"
private const val NOTIFICATIONS = "notifications"
private const val SEARCH = "search"
private const val PROFILE = "profile"
private const val INSTANCE_ABOUT = "instance_about"
private const val SETTINGS = "settings"
private const val HELP = "help"
private const val MUTED = "muted"
private const val FOLLOWING = "following/{id}"
private const val FOLLOWERS = "followers/{id}"

private fun followsRoute(id: String, following: Boolean) =
    (if (following) FOLLOWING else FOLLOWERS).replace("{id}", Uri.encode(id))

private const val BOOKMARKS = "bookmarks"
private const val FAVOURITES = "favourites"
private const val BLOCKED = "blocked"
private const val CHAT = "chat"
private const val COMPOSE_BASE = "compose"
private const val EDIT_PROFILE = "edit_profile"
private const val COMPOSE =
    "compose?replyId={replyId}&replyMentions={replyMentions}&replyTags={replyTags}&replyVis={replyVis}&editId={editId}&diary={diary}"

/**
 * Snarveiene «Nytt innlegg» (langt trykk på app-ikonet) setter denne; hovedskjermen åpner
 * skriveskjermen når riktig bruker er logget inn, og nullstiller den.
 * null = ingenting, [ANY] = den aktive brukeren, ellers nøkkelen til brukeren det gjelder.
 */
object PendingCompose {
    const val ANY = ""
    val requested = MutableStateFlow<String?>(null)

    /** Innlegget er et dagboknotat (fra dagbokpåminnelsen). Settes før [requested]. */
    var diary = false
}

/** Tekst og bilder/video som er delt til appen fra en annen app (dele-knappen). */
data class SharedContent(val text: String, val media: List<android.net.Uri>)

/**
 * Det som sist ble delt til appen. Skriveskjermen henter det (og nullstiller) når den vises,
 * eller med en gang hvis den allerede er åpen.
 */
object PendingShare {
    val content = MutableStateFlow<SharedContent?>(null)
}

/** Som [PendingCompose], men for trykk på timesoppsummeringen: åpner Varsler-fanen. */
object PendingNotifications {
    val requested = MutableStateFlow<String?>(null)
}

private val TopLevel = setOf(HOME, MEDIA, TAGS, DISCOVER, NOTIFICATIONS, SEARCH, PROFILE)

/** Fanene i bunnmenyen, i samme rekkefølge som knappene (brukes ved sveiping). */
private val TabOrder = listOf(HOME, MEDIA, TAGS, DISCOVER, NOTIFICATIONS, SEARCH, PROFILE)

/**
 * Pixelfed handler om bilder: der er «Bilder» startsiden, «Hjem» vises ikke, og «Discover» (trender) er med.
 * Ellers har «Emneknagger» egen fane, og «Bilder og video» er et valg i «Hjem».
 */
private fun tabsFor(pixelfed: Boolean) = if (pixelfed) TabOrder - HOME - TAGS else TabOrder - MEDIA - DISCOVER

/**
 * Sveip til venstre/høyre på en fane bytter til neste/forrige fane i bunnmenyen.
 * Loddrett rulling og ting som selv ruller sidelengs har forrang.
 */
private fun Modifier.swipeBetweenTabs(route: String?, tabs: List<String>, onNavigate: (String) -> Unit): Modifier {
    val index = tabs.indexOf(route)
    if (index < 0) return this
    return pointerInput(route, tabs) {
        val threshold = 80.dp.toPx()
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onHorizontalDrag = { change, dx ->
                change.consume() // ellers tolkes slutten av sveipet som et trykk på innlegget
                total += dx
            },
            onDragEnd = {
                val next = when {
                    total < -threshold -> index + 1
                    total > threshold -> index - 1
                    else -> -1
                }
                tabs.getOrNull(next)?.let(onNavigate)
            },
        )
    }
}

/** Retning (+1/-1) mellom to faner, eller null når en av dem ikke er en fane. */
private fun tabDirection(from: NavBackStackEntry, to: NavBackStackEntry): Int? {
    val a = TabOrder.indexOf(from.destination.route)
    val b = TabOrder.indexOf(to.destination.route)
    return if (a < 0 || b < 0 || a == b) null else if (b > a) 1 else -1
}

@Composable
fun PleromastiskRoot(auth: AuthViewModel) {
    val state by auth.state.collectAsStateWithLifecycle()
    var viewer by remember { mutableStateOf<Pair<List<MediaAttachment>, Int>?>(null) }
    // Chatten er ikke knyttet til Pleroma-brukeren, og holdes i live også når man bytter bruker
    val chat = rememberChatSession()
    // Hver bruker har sitt eget tema og bakgrunnsvalg: bytt når en annen bruker blir aktiv (eller alle er logget ut)
    LaunchedEffect(state.activeKey) {
        PT.choice = Graph.store.activeTheme ?: AppTheme.AUTO
        PT.showBackground = Graph.store.activeShowBackground
    }
    CompositionLocalProvider(LocalImageViewer provides { images, index -> viewer = images to index }) {
        Box(Modifier.fillMaxSize()) {
            if (!state.loggedIn) {
                LoginScreen(auth)
            } else {
                // Ny bruker: alle skjermer (og ViewModels) lages på nytt
                key(state.activeKey, state.isPixelfed) { MainScaffold(auth, state, chat) }
                if (state.addingAccount) {
                    Box(Modifier.fillMaxSize().background(PT.Bg)) {
                        LoginScreen(auth, onCancel = auth::cancelAddingAccount)
                    }
                }
            }
            // Bildevisningen ligger øverst, over alt annet (også bunnlinjen)
            viewer?.let { (images, index) -> ImageViewer(images, index) { viewer = null } }
        }
    }
}

@Composable
private fun MainScaffold(auth: AuthViewModel, state: AuthState, chat: ChatSession) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showChrome = route != null && !route.startsWith(COMPOSE_BASE) && route != EDIT_PROFILE
    val me = state.me

    // Valgt feed i «Hjem» og «Bilder», hver for seg (null = vanlig hjemmetidslinje)
    val listsVm: ListsViewModel = viewModel(key = "lists_${state.activeKey}")
    val lists by listsVm.lists.collectAsStateWithLifecycle()
    var selectedListId by rememberSaveable { mutableStateOf<String?>(null) }
    var mediaListId by rememberSaveable { mutableStateOf<String?>(null) }
    // Tidsrommet i «Discover» (Pixelfed): daily, monthly eller yearly
    var discoverRange by rememberSaveable { mutableStateOf("daily") }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showSwitcher by rememberSaveable { mutableStateOf(false) }
    var showMediaInfo by rememberSaveable { mutableStateOf(false) }
    var showChatInfo by rememberSaveable { mutableStateOf(false) }
    var showHealth by rememberSaveable { mutableStateOf(false) }
    var showListMembers by rememberSaveable { mutableStateOf<String?>(null) }
    var showFeedTags by rememberSaveable { mutableStateOf(false) }
    // Emneknaggene i emneknagg-feeden (lagres per bruker; skjermen lages på nytt ved brukerbytte)
    var feedTags by remember { mutableStateOf(Graph.store.feedTags) }
    // Ikke alle Pleroma-tjenere har helsesjekken slått på: knappen vises bare når den svarer med en status
    val healthAvailable by produceState(false, state.activeKey, state.isPleroma) {
        value = false
        if (state.isPleroma) value = runCatching { Graph.api.healthcheck() != null }.getOrDefault(false)
    }
    val feedId = if (route == MEDIA) mediaListId else selectedListId

    val context = LocalContext.current
    fun inFeed(tag: String) = feedTags.any { it.equals(tag, ignoreCase = true) }
    /** Legger [tag] til i eller fjerner den fra emneknagg-feeden. */
    fun toggleFeedTag(tag: String, showToast: Boolean = true) {
        val adding = !inFeed(tag)
        feedTags = if (adding) feedTags + tag else feedTags.filterNot { it.equals(tag, ignoreCase = true) }
        Graph.store.feedTags = feedTags
        if (showToast) {
            val msg = if (adding) R.string.tags_feed_added else R.string.tags_feed_removed
            Toast.makeText(context, context.getString(msg, tag), Toast.LENGTH_SHORT).show()
        }
    }

    fun homePosition() = state.activeKey?.let { FeedPosition(Graph.store, it) }

    fun go(target: String) = nav.navigate(target) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    /** [pin]: fremheving i «…»-menyen, bare på brukerens egen profilside. */
    fun actionsFor(vm: StatusListViewModel, pin: Boolean = false) = StatusActions(
        myId = me?.id,
        onOpenStatus = { nav.navigate("thread/${it.id}") },
        onOpenProfile = { nav.navigate("account/${it.id}") },
        onReply = { s -> nav.navigate(replyRoute(s, me?.acct)) },
        onBoost = vm::toggleBoost,
        onFavourite = vm::toggleFavourite,
        onBookmark = vm::toggleBookmark,
        onVote = vm::vote,
        onDelete = vm::delete,
        canEdit = state.canEdit,
        onEdit = { nav.navigate("compose?editId=${Uri.encode(it.id)}") },
        onPin = if (pin) vm::togglePin else null,
    )

    if (showAbout) AboutDialog(onDismiss = { showAbout = false })
    if (showMediaInfo) InfoDialog(R.string.title_media, R.string.media_info_text, onDismiss = { showMediaInfo = false })
    if (showHealth) HealthDialog(onDismiss = { showHealth = false })
    showListMembers?.let { listId ->
        // «Om» en liste: alle brukerne som er med i den, som «Favorittmarkert av»
        AccountsDialog(
            title = lists.firstOrNull { it.id == listId }?.title ?: stringResource(R.string.list_members_title),
            key = listId,
            load = { Graph.api.listAccounts(listId) },
            onOpenProfile = { nav.navigate("account/${it.id}") },
            onDismiss = { showListMembers = null },
        )
    }
    if (showFeedTags) {
        FeedTagsDialog(
            tags = feedTags,
            onOpen = { showFeedTags = false; nav.navigate("tag/${Uri.encode(it)}") },
            onRemove = { toggleFeedTag(it, showToast = false) },
            onDismiss = { showFeedTags = false },
        )
    }
    if (showChatInfo) InfoDialog(R.string.title_chat, R.string.chat_info_text, onDismiss = { showChatInfo = false })
    if (showSwitcher) {
        AccountSwitchDialog(
            accounts = state.accounts,
            activeKey = state.activeKey,
            onSelect = { showSwitcher = false; auth.switchTo(it) },
            onAdd = { showSwitcher = false; auth.startAddingAccount() },
            onDismiss = { showSwitcher = false },
        )
    }

    // Snarveien «Nytt innlegg»: åpne skriveskjermen (om den ikke allerede er åpen).
    // Gjelder den en annen bruker, venter vi til den brukeren er aktiv (skjermen lages da på nytt).
    LaunchedEffect(nav) {
        PendingCompose.requested.collect { requested ->
            if (requested == null || (requested != PendingCompose.ANY && requested != state.activeKey)) return@collect
            PendingCompose.requested.value = null
            if (nav.currentDestination?.route?.startsWith(COMPOSE_BASE) != true) {
                nav.navigate(if (PendingCompose.diary) "$COMPOSE_BASE?diary=true" else COMPOSE_BASE)
            }
        }
    }

    // Trykk på timesoppsummeringen: vis Varsler-fanen når riktig bruker er aktiv
    LaunchedEffect(nav) {
        PendingNotifications.requested.collect { requested ->
            if (requested == null || (requested != PendingCompose.ANY && requested != state.activeKey)) return@collect
            PendingNotifications.requested.value = null
            go(NOTIFICATIONS)
        }
    }

    // Android 13 og nyere: be om lov til å vise varsler (timesoppsummeringen), én gang
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (NotificationDigest.shouldAskPermission(Graph.appContext)) {
            NotificationDigest.markPermissionAsked(Graph.appContext)
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Dobbelttrykk på tomt område i toppfeltet ruller listen på skjermen til toppen
    val scrollToTop = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    // Dobbelttrykk på en menyknapp nederst ruller til toppen og laster feeden på nytt
    val refreshRequests = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }

    // Trykk på @omtale åpner profilen i appen. Ukjent konto slås opp via egen instans;
    // finnes den ikke der, åpnes lenken i nettleseren som før.
    val scope = rememberCoroutineScope()
    val openProfileLink = remember(nav) {
        { id: String?, url: String ->
            if (id != null) {
                nav.navigate("account/$id")
            } else {
                scope.launch {
                    val found = runCatching { Graph.api.search(url, "accounts", resolve = true).accounts.firstOrNull() }
                        .getOrNull()
                    if (found != null) nav.navigate("account/${found.id}")
                    else runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                }
            }
            Unit
        }
    }

    // Trykk på #emneknagg i et innlegg åpner emneknaggens tidslinje
    val openTag = remember(nav) { { tag: String -> nav.navigate("tag/${Uri.encode(tag)}") } }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            if (showChrome) {
                PTopBar(
                    title = when {
                        (route == HOME || route == MEDIA) && feedId != null -> feedTitle(feedId, lists) ?: titleFor(route)
                        route?.startsWith("tag/") == true -> "#" + entry?.arguments?.getString("tag").orEmpty()
                        else -> titleFor(route)
                    },
                    onBack = if (route in TopLevel) null else ({ nav.popBackStack() }),
                    onDoubleTap = { scrollToTop.tryEmit(Unit) },
                    titleContent = if (route == HOME || route == MEDIA) { title ->
                        ListMenuTitle(
                            title = title,
                            // Pixelfed har ikke lister (svarer alltid med en tom liste)
                            lists = lists,
                            showLists = !state.isPixelfed,
                            // Ikke Pixelfed: «Bilder og video» i stedet for «Emneknagger» (som har egen fane)
                            mediaInsteadOfTags = !state.isPixelfed,
                            selectedId = feedId,
                            onOpen = { listsVm.refresh() },
                            onSelect = { if (route == MEDIA) mediaListId = it else selectedListId = it },
                        )
                    } else null,
                    actions = {
                        if (route == NOTIFICATIONS) entry?.let { NewNotificationsBadge(viewModel(it)) }
                        // På en emneknagg: + legger den til i emneknagg-feeden, − fjerner den
                        if (route?.startsWith("tag/") == true) {
                            val tag = entry?.arguments?.getString("tag").orEmpty()
                            if (tag.isNotBlank()) {
                                val added = inFeed(tag)
                                IconButton(onClick = { toggleFeedTag(tag) }) {
                                    Icon(
                                        if (added) Icons.Filled.RemoveCircleOutline else Icons.Filled.AddCircleOutline,
                                        stringResource(if (added) R.string.tags_feed_remove else R.string.tags_feed_add),
                                        tint = PT.TopBarText,
                                    )
                                }
                            }
                        }
                        val localFeedShown = (route == HOME && selectedListId == LOCAL_FEED) ||
                            (state.isPixelfed && route == MEDIA && mediaListId == LOCAL_FEED)
                        if (localFeedShown) {
                            // Helsestatusen til tjeneren (/api/pleroma/healthcheck), bare på Pleroma med sjekken på
                            if (healthAvailable) {
                                IconButton(onClick = { showHealth = true }) {
                                    Icon(Icons.Filled.MonitorHeart, stringResource(R.string.health_button), tint = PT.TopBarText)
                                }
                            }
                            // «Om»-siden til instansen brukeren er logget inn på: Pleromas panel.html og
                            // tjenestevilkår, eller Mastodons beskrivelse og regler fra API-et
                            TextButton(onClick = { nav.navigate(INSTANCE_ABOUT) }) {
                                Text(stringResource(R.string.instance_about_button), color = PT.TopBarText)
                            }
                        } else if (route == HOME && feedId == null) {
                            // Bare på selve «Hjem», ikke på de andre feedene i menyen
                            IconButton(onClick = { nav.navigate(CHAT) }) {
                                Icon(Icons.AutoMirrored.Filled.Chat, stringResource(R.string.chat_button), tint = PT.TopBarText)
                            }
                        }
                        if (route == MEDIA || (route == HOME && feedId == MEDIA_FEED)) {
                            IconButton(onClick = { showMediaInfo = true }) {
                                Icon(Icons.Filled.Info, stringResource(R.string.media_info_button), tint = PT.TopBarText)
                            }
                        }
                        // Emneknagg-feeden: «Om» viser emneknaggene i den
                        if (route == TAGS || ((route == HOME || route == MEDIA) && feedId == TAGS_FEED)) {
                            TextButton(onClick = { showFeedTags = true }) {
                                Text(stringResource(R.string.instance_about_button), color = PT.TopBarText)
                            }
                        }
                        // En egen liste (ikke hjem, lokal, føderert eller emneknagger), i «Hjem» og «Bilder»: «Om» viser brukerne i listen
                        if ((route == HOME || route == MEDIA) && feedId != null && feedId != LOCAL_FEED && feedId != FEDERATED_FEED && feedId != TAGS_FEED && feedId != MEDIA_FEED) {
                            TextButton(onClick = { showListMembers = feedId }) {
                                Text(stringResource(R.string.instance_about_button), color = PT.TopBarText)
                            }
                        }
                        // Hjelp, ytterst til høyre på startsiden («Bilder» på Pixelfed, som ikke har «Hjem»), men ikke
                        // på de andre feedene i menyen
                        if (feedId == null && route == (if (state.isPixelfed) MEDIA else HOME)) {
                            IconButton(onClick = { nav.navigate(HELP) { launchSingleTop = true } }) {
                                Icon(Icons.AutoMirrored.Filled.Help, stringResource(R.string.help_title), tint = PT.TopBarText)
                            }
                        }
                        if (route == CHAT) {
                            IconButton(onClick = { showChatInfo = true }) {
                                Icon(Icons.Filled.Info, stringResource(R.string.chat_info_button), tint = PT.TopBarText)
                            }
                        }
                        if (route == PROFILE) {
                            IconButton(onClick = { showAbout = true }) {
                                Icon(Icons.Filled.Info, stringResource(R.string.about_button), tint = PT.TopBarText)
                            }
                            IconButton(onClick = { nav.navigate(SETTINGS) { launchSingleTop = true } }) {
                                Icon(Icons.Filled.Settings, stringResource(R.string.settings_title), tint = PT.TopBarText)
                            }
                        }
                    },
                )
            }
        },
        // Navigasjonsknapper og «skriv»-knappen ligger alltid nederst på siden.
        bottomBar = { if (showChrome) PBottomBar(
                route,
                pixelfed = state.isPixelfed,
                onNavigate = ::go,
                onDoubleTap = { scrollToTop.tryEmit(Unit); refreshRequests.tryEmit(Unit) },
                onCompose = { nav.navigate(COMPOSE_BASE) },
                onSwitchAccount = { showSwitcher = true },
            ) },
    ) { pad ->
        CompositionLocalProvider(
            LocalHashtagClick provides openTag,
            LocalProfileLinkClick provides openProfileLink,
            LocalScrollToTop provides scrollToTop,
            LocalRefreshRequests provides refreshRequests,
        ) {
        NavHost(
            navController = nav,
            startDestination = if (state.isPixelfed) MEDIA else HOME,
            // consumeWindowInsets: imePadding() på sidene trekker fra bunnmenyen, som tastaturet uansett dekker
            modifier = (if (showChrome) Modifier.padding(pad).consumeWindowInsets(pad) else Modifier).swipeBetweenTabs(route, tabsFor(state.isPixelfed), ::go),
            // Mellom faner glir siden inn fra siden den ligger på; ellers vanlig toning
            enterTransition = {
                tabDirection(initialState, targetState)?.let { dir -> slideInHorizontally { w -> dir * w } }
                    ?: fadeIn(tween(700))
            },
            exitTransition = {
                tabDirection(initialState, targetState)?.let { dir -> slideOutHorizontally { w -> -dir * w } }
                    ?: fadeOut(tween(700))
            },
        ) {
            composable(HOME) {
                val listId = selectedListId
                if (listId == MEDIA_FEED) {
                    // «Bilder og video»: hjemmetidslinjen, men bare innlegg med bilder/video, bildet først
                    val vm: MediaFeedViewModel = viewModel(
                        key = "media_$HOME",
                        factory = viewModelFactory {
                            initializer { MediaFeedViewModel { maxId -> Graph.api.timeline(TimelineKind.HOME, maxId) } }
                        },
                    )
                    StatusFeed(vm, actionsFor(vm), header = { updateBanner() }, emptyText = R.string.empty_media) { s, a ->
                        MediaPostCard(s, a)
                    }
                } else {
                val vm: PagedStatusViewModel = when (listId) {
                    null -> viewModel<TimelineViewModel>(
                        key = "tl_$HOME",
                        factory = viewModelFactory { initializer { TimelineViewModel(TimelineKind.HOME, homePosition()) } },
                    )
                    LOCAL_FEED -> viewModel<TimelineViewModel>(
                        key = "tl_local",
                        factory = viewModelFactory { initializer { TimelineViewModel(TimelineKind.LOCAL) } },
                    )
                    FEDERATED_FEED -> viewModel<TimelineViewModel>(
                        key = "tl_federated",
                        factory = viewModelFactory { initializer { TimelineViewModel(TimelineKind.FEDERATED) } },
                    )
                    TAGS_FEED -> {
                        // Ny ViewModel når emneknaggene endres, så feeden lastes på nytt
                        val tags = feedTags
                        viewModel<TagsFeedViewModel>(
                            key = "tags_" + tags.joinToString(","),
                            factory = viewModelFactory { initializer { TagsFeedViewModel(tags) } },
                        )
                    }
                    else -> viewModel<ListTimelineViewModel>(
                        key = "list_$listId",
                        factory = viewModelFactory { initializer { ListTimelineViewModel(listId) } },
                    )
                }
                StatusFeed(
                    vm, actionsFor(vm), header = { updateBanner() },
                    emptyText = if (listId == TAGS_FEED && feedTags.isEmpty()) R.string.tags_feed_empty else R.string.empty_timeline,
                )
                }
            }
            composable(TAGS) {
                // Emneknagg-feeden som egen fane; ny ViewModel når emneknaggene endres
                val tags = feedTags
                val vm: TagsFeedViewModel = viewModel(
                    key = "tags_" + tags.joinToString(","),
                    factory = viewModelFactory { initializer { TagsFeedViewModel(tags) } },
                )
                StatusFeed(
                    vm, actionsFor(vm),
                    emptyText = if (tags.isEmpty()) R.string.tags_feed_empty else R.string.empty_timeline,
                )
            }
            composable(MEDIA) {
                // Samme feeder som i «Hjem», men bare innlegg med bilder/video, bildet først
                val listId = mediaListId
                val tags = feedTags
                val vm: MediaFeedViewModel = viewModel(
                    key = "media_${listId ?: HOME}" + if (listId == TAGS_FEED) "_" + tags.joinToString(",") else "",
                    factory = viewModelFactory {
                        initializer {
                            // Startsiden på Pixelfed: åpner der man slapp, som «Hjem» ellers
                            MediaFeedViewModel(if (listId == null) homePosition() else null) { maxId ->
                                when (listId) {
                                    null -> Graph.api.timeline(TimelineKind.HOME, maxId)
                                    LOCAL_FEED -> Graph.api.timeline(TimelineKind.LOCAL, maxId, onlyMedia = true)
                                    FEDERATED_FEED -> Graph.api.timeline(TimelineKind.FEDERATED, maxId, onlyMedia = true)
                                    TAGS_FEED -> Graph.api.tagsTimeline(tags, maxId, onlyMedia = true)
                                    else -> Graph.api.listTimeline(listId, maxId)
                                }
                            }
                        }
                    },
                )
                StatusFeed(
                    vm, actionsFor(vm),
                    // Uten «Hjem» (Pixelfed) vises oppdateringsbanneret her
                    header = if (state.isPixelfed) ({ updateBanner() }) else null,
                    emptyText = if (listId == TAGS_FEED && tags.isEmpty()) R.string.tags_feed_empty else R.string.empty_media,
                ) { s, a -> MediaPostCard(s, a) }
            }
            composable(DISCOVER) {
                val range = discoverRange
                val vm: DiscoverViewModel = viewModel(
                    key = "discover_$range",
                    factory = viewModelFactory { initializer { DiscoverViewModel(range) } },
                )
                StatusFeed(
                    vm, actionsFor(vm),
                    header = {
                        item {
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    "daily" to stringResource(R.string.discover_daily),
                                    "monthly" to stringResource(R.string.discover_monthly),
                                    "yearly" to stringResource(R.string.discover_yearly),
                                ).forEach { (r, label) ->
                                    PButton(label, { discoverRange = r }, Modifier.weight(1f), filled = range == r)
                                }
                            }
                        }
                    },
                    emptyText = R.string.empty_discover,
                ) { s, a -> MediaPostCard(s, a) }
            }
            composable(NOTIFICATIONS) {
                val vm: NotificationsViewModel = viewModel()
                // Telleren for nye varsler nullstilles når man går vekk fra varselsiden
                DisposableEffect(vm) { onDispose { vm.markSeen() } }
                NotificationsScreen(
                    vm,
                    onOpenStatus = { nav.navigate("thread/$it") },
                    onOpenProfile = { nav.navigate("account/${it.id}") },
                )
            }
            composable(PROFILE) {
                if (me == null) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.CircularProgressIndicator(color = PT.Link)
                    }
                } else {
                    val vm: AccountViewModel = viewModel(
                        key = "me_${me.id}",
                        factory = viewModelFactory { initializer { AccountViewModel(me.id) } },
                    )
                    LaunchedEffect(me) { vm.showUpdated(me) }
                    AccountScreen(
                        me.id, true, vm, actionsFor(vm, pin = true),
                        onLogout = { auth.logout() },
                        onSwitchAccount = { showSwitcher = true },
                        onEditProfile = { nav.navigate(EDIT_PROFILE) },
                        onOpenFollows = { following -> nav.navigate(followsRoute(me.id, following)) },
                        onOpenBookmarks = { nav.navigate(BOOKMARKS) },
                        onOpenFavourites = { nav.navigate(FAVOURITES) },
                    )
                }
            }
            composable(SEARCH) {
                val vm: SearchViewModel = viewModel()
                SearchScreen(
                    vm,
                    onOpenAccount = { nav.navigate("account/${it.id}") },
                    onOpenTag = { nav.navigate("tag/${Uri.encode(it)}") },
                )
            }
            composable(SETTINGS) {
                Graph.store.active?.let { account ->
                    SettingsScreen(account, onOpenMuted = { nav.navigate(MUTED) }, onOpenBlocked = { nav.navigate(BLOCKED) })
                }
            }
            listOf(BOOKMARKS, FAVOURITES).forEach { page ->
                composable(page) {
                    val vm: SavedPostsViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                SavedPostsViewModel { next ->
                                    if (page == BOOKMARKS) Graph.api.bookmarks(next) else Graph.api.favourites(next)
                                }
                            }
                        },
                    )
                    StatusFeed(
                        vm, actionsFor(vm),
                        emptyText = if (page == BOOKMARKS) R.string.bookmarks_empty else R.string.favourites_empty,
                    ) { s, a -> if (state.isPixelfed) MediaPostCard(s, a) else StatusCard(s, a) }
                }
            }
            listOf(MUTED, BLOCKED).forEach { page ->
                composable(page) {
                    val vm: HiddenAccountsViewModel = viewModel(
                        factory = viewModelFactory { initializer { HiddenAccountsViewModel(blocks = page == BLOCKED) } },
                    )
                    HiddenAccountsScreen(vm, onOpenProfile = { nav.navigate("account/${it.id}") })
                }
            }
            listOf(FOLLOWING, FOLLOWERS).forEach { page ->
                composable(page, arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                    val id = e.arguments?.getString("id").orEmpty()
                    val vm: AccountsViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer { AccountsViewModel { next -> Graph.api.follows(id, page == FOLLOWING, next) } }
                        },
                    )
                    FollowsScreen(vm, onOpenProfile = { nav.navigate("account/${it.id}") })
                }
            }
            composable(HELP) { HelpScreen(state.isPixelfed) }
            composable(INSTANCE_ABOUT) { InstanceAboutScreen(state.isPleroma) }
            composable(CHAT) { ChatScreen(chat) }
            composable("tag/{tag}", arguments = listOf(navArgument("tag") { type = NavType.StringType })) { e ->
                val tag = e.arguments?.getString("tag").orEmpty()
                // Pixelfed: emneknaggen vises som bilde-feed, som i «Bilder»
                val pixelfed = state.isPixelfed
                val vm: TagViewModel = viewModel(
                    key = "tag_$tag",
                    factory = viewModelFactory { initializer { TagViewModel(tag, onlyMedia = pixelfed) } },
                )
                if (pixelfed) {
                    StatusFeed(vm, actionsFor(vm), emptyText = R.string.empty_media) { s, a -> MediaPostCard(s, a) }
                } else {
                    StatusFeed(vm, actionsFor(vm))
                }
            }
            composable("account/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                val id = e.arguments?.getString("id").orEmpty()
                val vm: AccountViewModel = viewModel(
                    key = "acc_$id",
                    factory = viewModelFactory { initializer { AccountViewModel(id) } },
                )
                LaunchedEffect(me) { me?.let(vm::showUpdated) }
                AccountScreen(
                    id, id == me?.id, vm, actionsFor(vm, pin = id == me?.id),
                    onLogout = { auth.logout() },
                    onSwitchAccount = { showSwitcher = true },
                    onEditProfile = { nav.navigate(EDIT_PROFILE) },
                    onOpenFollows = { following -> nav.navigate(followsRoute(id, following)) },
                    onOpenBookmarks = { nav.navigate(BOOKMARKS) },
                    onOpenFavourites = { nav.navigate(FAVOURITES) },
                )
            }
            composable(EDIT_PROFILE) {
                val vm: EditProfileViewModel = viewModel(key = "edit_profile_${state.activeKey}")
                EditProfileScreen(
                    vm,
                    onSaved = { updated -> auth.profileUpdated(updated); nav.popBackStack() },
                    onClose = { nav.popBackStack() },
                )
            }
            composable("thread/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                val id = e.arguments?.getString("id").orEmpty()
                val vm: ThreadViewModel = viewModel(
                    key = "thr_$id",
                    factory = viewModelFactory { initializer { ThreadViewModel(id) } },
                )
                ThreadScreen(id, vm, actionsFor(vm))
            }
            composable(
                COMPOSE,
                arguments = listOf(
                    navArgument("replyId") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("replyMentions") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("replyTags") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("replyVis") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("editId") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("diary") { type = NavType.BoolType; defaultValue = false },
                ),
            ) { e ->
                ComposeScreen(
                    replyId = e.arguments?.getString("replyId"),
                    replyMentions = e.arguments?.getString("replyMentions"),
                    replyTags = e.arguments?.getString("replyTags"),
                    replyVisibility = e.arguments?.getString("replyVis"),
                    editId = e.arguments?.getString("editId"),
                    diary = e.arguments?.getBoolean("diary") == true,
                    maxChars = state.maxChars,
                    altLimit = state.altLimit,
                    postFormats = state.postFormats,
                    onClose = { nav.popBackStack() },
                )
            }
        }
        }
    }
}

private fun replyRoute(s: Status, myAcct: String?): String {
    val handles = (listOf(s.account.acct) + s.mentions.map { it.acct })
        .filter { it.isNotBlank() && it != myAcct }
        .distinct()
        .joinToString(" ")
    val tags = hashtagsIn(s.content, s.tags.map { it.name }).joinToString(" ")
    return "compose?replyId=${Uri.encode(s.id)}&replyMentions=${Uri.encode(handles)}" +
        "&replyTags=${Uri.encode(tags)}&replyVis=${Uri.encode(s.visibility)}"
}

/** Navnet på en valgt feed i Hjem/Bilder, eller null når listen ikke (lenger) finnes. */
@Composable
private fun feedTitle(feedId: String, lists: List<MastoList>): String? = when (feedId) {
    LOCAL_FEED -> stringResource(R.string.menu_local_feed)
    FEDERATED_FEED -> stringResource(R.string.title_federated)
    TAGS_FEED -> stringResource(R.string.menu_tags_feed)
    MEDIA_FEED -> stringResource(R.string.title_media)
    else -> lists.firstOrNull { it.id == feedId }?.title
}

@Composable
private fun titleFor(route: String?): String = stringResource(
    when {
        route == HOME -> R.string.title_home
        route == MEDIA -> R.string.title_media
        route == TAGS -> R.string.menu_tags_feed
        route == DISCOVER -> R.string.title_discover
        route == NOTIFICATIONS -> R.string.title_notifications
        route == SEARCH -> R.string.title_search
        route == PROFILE -> R.string.title_profile
        route == SETTINGS -> R.string.settings_title
        route == HELP -> R.string.help_title
        route == BOOKMARKS -> R.string.bookmarks_title
        route == FAVOURITES -> R.string.favourites_title
        route == FOLLOWING -> R.string.profile_following
        route == FOLLOWERS -> R.string.profile_followers
        route == MUTED -> R.string.muted_title
        route == BLOCKED -> R.string.blocked_title
        route == INSTANCE_ABOUT -> R.string.instance_about_title
        route == CHAT -> R.string.title_chat
        route?.startsWith("thread") == true -> R.string.title_thread
        else -> R.string.title_account
    },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PTopBar(
    title: String,
    onBack: (() -> Unit)?,
    onDoubleTap: () -> Unit = {},
    titleContent: (@Composable (String) -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    // Knapper og tittelmeny tar sine egne trykk; dobbelttrykk på resten av feltet fanges her
    Column(Modifier.pointerInput(Unit) { detectTapGestures(onDoubleTap = { onDoubleTap() }) }) {
        TopAppBar(
            title = {
                if (titleContent != null) titleContent(title)
                else Text(title, color = PT.TopBarText, fontWeight = FontWeight.Bold)
            },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = PT.TopBarText)
                    }
                }
            },
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(containerColor = PT.TopBar),
        )
        HorizontalDivider(color = PT.Border)
    }
}

/** Bunnlinje: Hjem · Emneknagger (Pixelfed: Bilder · Discover) · Varsler · Søk · [Skriv] · Profil (langt trykk: bytt bruker) */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PBottomBar(
    route: String?,
    /** Pixelfed: uten «Hjem», med «Discover». */
    pixelfed: Boolean,
    onNavigate: (String) -> Unit,
    onDoubleTap: () -> Unit,
    onCompose: () -> Unit,
    onSwitchAccount: () -> Unit,
) {
    // Bare ikoner; hold inne et ikon for å se hva det heter (forsvinner av seg selv etter litt)
    var peek by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(peek) {
        if (peek != null) {
            delay(1500)
            peek = null
        }
    }
    val haptic = LocalHapticFeedback.current
    val showLabel = { label: Int ->
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        peek = label
    }
    // Første trykk navigerer med en gang; et nytt trykk på samme knapp like etter er et dobbelttrykk
    val doubleTapTimeout = LocalViewConfiguration.current.doubleTapTimeoutMillis
    var lastTap by remember { mutableStateOf<Pair<String, Long>?>(null) }
    val tap = { target: String ->
        val now = System.currentTimeMillis()
        val prev = lastTap
        onNavigate(target)
        if (prev != null && prev.first == target && now - prev.second <= doubleTapTimeout) {
            lastTap = null
            onDoubleTap()
        } else {
            lastTap = target to now
        }
    }
    Column(Modifier.fillMaxWidth().background(PT.TopBar)) {
        HorizontalDivider(color = PT.Border)
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().height(58.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!pixelfed) {
                NavItem(Icons.Filled.Home, R.string.nav_home, route == HOME, peek == R.string.nav_home, { showLabel(R.string.nav_home) }) { tap(HOME) }
                NavItem(Icons.Filled.Tag, R.string.menu_tags_feed, route == TAGS, peek == R.string.menu_tags_feed, { showLabel(R.string.menu_tags_feed) }) { tap(TAGS) }
            }
            if (pixelfed) {
                NavItem(Icons.Filled.Image, R.string.nav_media, route == MEDIA, peek == R.string.nav_media, { showLabel(R.string.nav_media) }) { tap(MEDIA) }
                NavItem(Icons.Filled.Explore, R.string.nav_discover, route == DISCOVER, peek == R.string.nav_discover, { showLabel(R.string.nav_discover) }) { tap(DISCOVER) }
            }
            NavItem(Icons.Filled.Notifications, R.string.nav_notifications, route == NOTIFICATIONS, peek == R.string.nav_notifications, { showLabel(R.string.nav_notifications) }) {
                tap(NOTIFICATIONS)
            }
            NavItem(Icons.Filled.Search, R.string.nav_search, route == SEARCH, peek == R.string.nav_search, { showLabel(R.string.nav_search) }) { tap(SEARCH) }
            // «Skriv nytt innlegg»: fremhevet knapp midt i linjen
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(46.dp)
                        .background(PT.Link)
                        .border(1.dp, PT.Border)
                        .combinedClickable(onLongClick = { showLabel(R.string.nav_compose) }, onClick = onCompose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Edit, stringResource(R.string.nav_compose), tint = PT.Fg)
                    if (peek == R.string.nav_compose) NavLabel(R.string.nav_compose, above = 58.dp)
                }
            }
            // Langt trykk på Profil åpner «Bytt bruker» i stedet for å vise navnet
            NavItem(Icons.Filled.Person, R.string.nav_profile, route == PROFILE, false, {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onSwitchAccount()
            }) { tap(PROFILE) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.NavItem(
    icon: ImageVector,
    label: Int,
    selected: Boolean,
    showLabel: Boolean,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
) {
    val tint = if (selected) PT.NavActive else PT.Link
    Column(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .height(58.dp)
            .combinedClickable(onLongClick = onLongClick, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, stringResource(label), tint = tint, modifier = Modifier.size(24.dp))
            if (showLabel) NavLabel(label, above = 47.dp)
        }
    }
}

/**
 * Navnet på en menyknapp, vist i en liten boks rett over menylinjen etter et langt trykk.
 * [above] er avstanden fra bunnen av ikonet til litt over toppen av linjen.
 */
@Composable
private fun NavLabel(label: Int, above: Dp) {
    Popup(
        alignment = Alignment.BottomCenter,
        offset = with(LocalDensity.current) { IntOffset(0, -above.roundToPx()) },
    ) {
        Text(
            stringResource(label),
            color = PT.Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            modifier = Modifier
                .background(PT.Link)
                .border(1.dp, PT.Border)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

/** «X nye varsler» øverst til høyre på varselsiden, etter oppdatering. */
@Composable
private fun NewNotificationsBadge(vm: NotificationsViewModel) {
    val count by vm.newCount.collectAsStateWithLifecycle()
    if (count > 0) {
        Text(
            pluralStringResource(R.plurals.new_notifications, count, count),
            color = PT.TopBarText,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.padding(end = 12.dp),
        )
    }
}

/** «Hjem ▾» – trykk for å bytte mellom hjemmetidslinjen og egne lister. */
@Composable
private fun ListMenuTitle(
    title: String,
    lists: List<MastoList>,
    showLists: Boolean,
    /** Vis «Bilder og video» ([MEDIA_FEED]) i stedet for «Emneknagger» ([TAGS_FEED]). */
    mediaInsteadOfTags: Boolean,
    selectedId: String?,
    onOpen: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .clickable { open = true; onOpen() }
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = PT.TopBarText, fontWeight = FontWeight.Bold, maxLines = 1)
            Icon(
                Icons.Filled.ArrowDropDown, stringResource(R.string.lists_choose),
                tint = PT.TopBarText,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(R.string.title_home),
                        color = if (selectedId == null) PT.TopBarText else PT.FgText,
                        fontWeight = if (selectedId == null) FontWeight.Bold else FontWeight.Normal,
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Home, null, tint = PT.Link) },
                onClick = { open = false; onSelect(null) },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(R.string.menu_local_feed),
                        color = if (selectedId == LOCAL_FEED) PT.TopBarText else PT.FgText,
                        fontWeight = if (selectedId == LOCAL_FEED) FontWeight.Bold else FontWeight.Normal,
                    )
                },
                leadingIcon = { Icon(Icons.Filled.People, null, tint = PT.Link) },
                onClick = { open = false; onSelect(LOCAL_FEED) },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(R.string.title_federated),
                        color = if (selectedId == FEDERATED_FEED) PT.TopBarText else PT.FgText,
                        fontWeight = if (selectedId == FEDERATED_FEED) FontWeight.Bold else FontWeight.Normal,
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Public, null, tint = PT.Link) },
                onClick = { open = false; onSelect(FEDERATED_FEED) },
            )
            val (extraId, extraLabel, extraIcon) =
                if (mediaInsteadOfTags) Triple(MEDIA_FEED, R.string.title_media, Icons.Filled.Image)
                else Triple(TAGS_FEED, R.string.menu_tags_feed, Icons.Filled.Tag)
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(extraLabel),
                        color = if (selectedId == extraId) PT.TopBarText else PT.FgText,
                        fontWeight = if (selectedId == extraId) FontWeight.Bold else FontWeight.Normal,
                    )
                },
                leadingIcon = { Icon(extraIcon, null, tint = PT.Link) },
                onClick = { open = false; onSelect(extraId) },
            )
            if (!showLists) return@DropdownMenu
            HorizontalDivider(color = PT.Border.copy(alpha = 0.5f))
            DropdownMenuItem(
                enabled = false,
                text = { Text(stringResource(R.string.lists_header), color = PT.Muted, fontSize = 12.sp) },
                onClick = {},
            )
            if (lists.isEmpty()) {
                DropdownMenuItem(
                    enabled = false,
                    text = { Text(stringResource(R.string.lists_none), color = PT.Muted) },
                    onClick = {},
                )
            }
            lists.forEach { l ->
                val selected = l.id == selectedId
                DropdownMenuItem(
                    text = {
                        Text(
                            l.title,
                            color = if (selected) PT.TopBarText else PT.FgText,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.List, null, tint = PT.Link) },
                    onClick = { open = false; onSelect(l.id) },
                )
            }
        }
    }
}

/** «Om» emneknagg-feeden: emneknaggene i den. Trykk åpner emneknaggen, − fjerner den fra feeden. */
@Composable
private fun FeedTagsDialog(
    tags: List<String>,
    onOpen: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, PT.Border),
        containerColor = PT.Fg,
        title = { Text(stringResource(R.string.tags_feed_about_title), color = PT.TopBarText, fontWeight = FontWeight.Bold) },
        text = {
            if (tags.isEmpty()) {
                Text(stringResource(R.string.tags_feed_empty), color = PT.Muted)
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    tags.forEach { tag ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpen(tag) }.padding(start = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("#$tag", color = PT.Link, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onRemove(tag) }) {
                                Icon(Icons.Filled.RemoveCircleOutline, stringResource(R.string.tags_feed_remove), tint = PT.Muted)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.about_close), color = PT.Link)
            }
        },
    )
}

/** Kort forklaring av en side, fra info-ikonet øverst til høyre (Bilder, Matrix). */
@Composable
private fun InfoDialog(title: Int, text: Int, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, PT.Border),
        containerColor = PT.Fg,
        title = {
            Text(stringResource(title), color = PT.TopBarText, fontWeight = FontWeight.Bold)
        },
        text = { Text(stringResource(text), color = PT.Text) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.about_close), color = PT.Link)
            }
        },
    )
}

private const val REPO_URL = "https://github.com/Gauteweb/Feditastic"

/** Infoboks som åpnes fra info-ikonet øverst til høyre på «Hjem». */
@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, PT.Border),
        containerColor = PT.Fg,
        title = {
            Text(stringResource(R.string.about_title), color = PT.TopBarText, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.about_p1), color = PT.Text)
                Text(
                    buildAnnotatedString {
                        append(stringResource(R.string.about_p3))
                        append(" ")
                        withLink(
                            LinkAnnotation.Url(
                                REPO_URL,
                                TextLinkStyles(SpanStyle(color = PT.Link, textDecoration = TextDecoration.Underline)),
                            ),
                        ) { append(REPO_URL) }
                    },
                    color = PT.Text,
                )
                // Versjonen hentes fra appen selv (versionName i app/build.gradle.kts)
                val context = LocalContext.current
                val version = remember {
                    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
                        .getOrNull().orEmpty()
                }
                Text(stringResource(R.string.about_version, version), color = PT.Text)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.about_close), color = PT.Link)
            }
        },
    )
}
