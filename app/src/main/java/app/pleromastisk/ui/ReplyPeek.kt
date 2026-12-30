package app.pleromastisk.ui

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import app.pleromastisk.Graph
import app.pleromastisk.R
import app.pleromastisk.data.Status
import app.pleromastisk.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Hvor stor del av skjermen (over tastaturet) innlegget man svarer på kan ta. */
private const val MaxShare = 0.4f

/** Fart (px/s) som avgjør retningen når man slipper, uansett hvor langt man har dratt. */
private const val FlingVelocity = 400f

/** Hvor langt svardialogen er dratt ned: 0 = helt oppe, 1 = innlegget under er helt synlig. */
@Stable
class ReplyPeekState(initial: Float = 0f) {
    var fraction by mutableFloatStateOf(initial)
        private set

    /** Høyden på innlegget når det er helt synlig, i piksler. */
    internal var height = 0

    /** Øker ved hver bevegelse, så et nytt drag overtar for en animasjon som pågår. */
    private var move = 0

    /** Flytter dialogen [dy] piksler og returnerer hvor mye som faktisk ble brukt. */
    fun dragBy(dy: Float): Float {
        if (height <= 0) return 0f
        move++
        val before = fraction
        fraction = (before + dy / height).coerceIn(0f, 1f)
        return (fraction - before) * height
    }

    /** Åpner eller lukker helt når man slipper. */
    suspend fun settle(velocity: Float) {
        if (fraction == 0f || fraction == 1f) return
        val open = if (abs(velocity) > FlingVelocity) velocity > 0 else fraction > 0.5f
        animateTo(open)
    }

    suspend fun toggle() = animateTo(fraction < 0.5f)

    private suspend fun animateTo(open: Boolean) {
        val mine = ++move
        animate(fraction, if (open) 1f else 0f) { v, _ -> if (mine == move) fraction = v.coerceIn(0f, 1f) }
    }

    /** Lar et drag i selve skjemaet flytte dialogen: ned når det er rullet til toppen, og opp igjen. */
    val nestedScroll = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
            if (source == NestedScrollSource.UserInput && available.y < 0 && fraction > 0f) {
                Offset(0f, dragBy(available.y))
            } else {
                Offset.Zero
            }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
            if (source == NestedScrollSource.UserInput && available.y > 0) {
                Offset(0f, dragBy(available.y))
            } else {
                Offset.Zero
            }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (fraction == 0f || fraction == 1f) return Velocity.Zero
            settle(available.y)
            return available
        }
    }

    companion object {
        // Lagres som helt åpen eller lukket, så den ikke blir stående halvveis
        val Saver = Saver<ReplyPeekState, Boolean>({ it.fraction > 0.5f }, { ReplyPeekState(if (it) 1f else 0f) })
    }
}

@Composable
fun rememberReplyPeekState(): ReplyPeekState = rememberSaveable(saver = ReplyPeekState.Saver) { ReplyPeekState() }

/** Gjør tittellinjen til et håndtak som kan dras (eller trykkes på) for å vise innlegget. */
@Composable
fun Modifier.replyPeekHandle(state: ReplyPeekState): Modifier {
    val scope = rememberCoroutineScope()
    val label = stringResource(if (state.fraction > 0.5f) R.string.reply_peek_hide else R.string.reply_peek_show)
    return this
        .draggable(
            state = rememberDraggableState { state.dragBy(it) },
            orientation = Orientation.Vertical,
            onDragStopped = { velocity -> state.settle(velocity) },
        )
        .clickable(onClickLabel = label) { scope.launch { state.toggle() } }
}

/** Den lille streken som viser at dialogen kan dras. */
@Composable
fun ReplyPeekGrip(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(36.dp, 4.dp).background(PT.Muted, RoundedCornerShape(2.dp)))
    }
}

/** Teksten i innlegget man svarer på (uten bilder og video). Avdekkes når dialogen dras ned. */
@Composable
fun ReplyPeek(statusId: String, state: ReplyPeekState) {
    var status by remember(statusId) { mutableStateOf<Status?>(null) }
    var error by remember(statusId) { mutableStateOf<String?>(null) }
    LaunchedEffect(statusId) {
        try {
            status = Graph.api.status(statusId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.userMessage()
        }
    }

    Box(
        Modifier
            .fillMaxWidth()
            .background(PT.Fg)
            .clipToBounds()
            .layout { measurable, constraints ->
                val max = (constraints.maxHeight * MaxShare).roundToInt()
                val p = measurable.measure(constraints.copy(minHeight = 0, maxHeight = max))
                val h = (p.height * state.fraction).roundToInt()
                // Ikke plassert når den er lukket, så skjermlesere hopper over den
                layout(p.width, h) { if (h > 0) p.place(0, 0) }
            }
            .onSizeChanged { state.height = it.height },
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val s = status
            when {
                s != null -> PeekContent(s)
                error != null -> Text(error.orEmpty(), color = PT.Muted)
                else -> CircularProgressIndicator(
                    Modifier.size(24.dp).align(Alignment.CenterHorizontally), color = PT.Link, strokeWidth = 2.dp,
                )
            }
        }
    }
}

@Composable
private fun PeekContent(s: Status) {
    var revealed by rememberSaveable(s.id) { mutableStateOf(s.spoilerText.isBlank() || PT.expandWarnings) }
    EmojiText(
        s.account.name, s.account.emojis,
        style = MaterialTheme.typography.bodyMedium, color = PT.Text, fontWeight = FontWeight.Bold, maxLines = 1,
    )
    Text("@" + s.account.acct, style = MaterialTheme.typography.bodySmall, color = PT.Muted, maxLines = 1)
    if (s.spoilerText.isNotBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.Warning, null, tint = PT.Orange, modifier = Modifier.size(18.dp))
            EmojiText(s.spoilerText, s.emojis, Modifier.weight(1f), color = PT.Text, fontWeight = FontWeight.Bold)
            PButton(
                text = stringResource(if (revealed) R.string.show_less else R.string.show_more),
                onClick = { revealed = !revealed },
            )
        }
    }
    if (!revealed) return
    if (isBlankHtml(s.content)) {
        Text(stringResource(R.string.reply_peek_no_text), color = PT.Muted)
    } else {
        // Lenkene er ikke klikkbare: å åpne en profil eller emneknagg herfra ville forkastet svaret
        RichText(
            s.content, s.emojis, style = MaterialTheme.typography.bodyMedium, color = PT.Text,
            clickableLinks = false,
        )
    }
}
