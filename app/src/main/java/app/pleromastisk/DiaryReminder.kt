package app.pleromastisk

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.pleromastisk.data.SavedAccount
import app.pleromastisk.data.Status
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Dagbok: et daglig varsel, på et tidspunkt brukeren velger, om å skrive et dagboknotat. Vises bare
 * hvis brukeren ikke har skrevet noe nytt innlegg (med dagbok-emneknaggen, om en er valgt) siden samme
 * tid dagen før. Slås på for hver bruker.
 *
 * Bruker en vanlig (ikke nøyaktig) alarm, som ikke krever noen egen tillatelse: Android kan vente litt
 * med den når telefonen ligger i dvale.
 */
object DiaryReminder {
    /** Settes når skriveskjermen åpnes fra påminnelsen, så innlegget får dagbokoppsettet. */
    const val EXTRA_DIARY = "app.feditastic.extra.DIARY"

    private const val CHANNEL = "diary"
    private const val PREFS = "diary"
    private const val NEXT = "next_"
    private const val WORK = "diary_"

    /** Har telefonen vært av lenge etter tidspunktet, hoppes påminnelsen over til neste dag. */
    private const val MAX_DELAY_MS = 6 * 3600_000L

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Lagrer valget for brukeren [key] og setter opp (eller fjerner) alarmen. */
    fun configure(context: Context, key: String, on: Boolean, minute: Int) {
        // Neste tidspunkt regnes ut på nytt i sync(), som kalles når brukeren er lagret
        prefs(context).edit().remove(NEXT + key).apply()
        Graph.store.updateAccount(key) { it.copy(diaryOn = on, diaryMinute = minute) }
    }

    /**
     * Setter alarmene slik brukerne har valgt. Tidspunktene huskes, så en alarm som skulle ha gått mens
     * telefonen var av, går med en gang (se [MAX_DELAY_MS]).
     */
    fun sync(context: Context, accounts: List<SavedAccount>) {
        val prefs = prefs(context)
        val on = accounts.filter { it.diaryOn }
        val keep = on.map { NEXT + it.key }.toSet()
        val off = accounts.filterNot { it.diaryOn }.map { it.key } +
            prefs.all.keys.filter { it.startsWith(NEXT) && it !in keep }.map { it.removePrefix(NEXT) }
        off.toSet().forEach { key ->
            prefs.edit().remove(NEXT + key).apply()
            alarms(context).cancel(alarmIntent(context, key))
        }
        for (account in on) {
            val stored = prefs.getLong(NEXT + account.key, 0L)
            setAlarm(context, account.key, if (stored > 0) stored else next(account))
        }
    }

    /** Klokken eller tidssonen er endret: regn ut tidspunktene som ikke er passert, på nytt. */
    fun clockChanged(context: Context) {
        val prefs = prefs(context)
        val now = System.currentTimeMillis()
        prefs.all.filter { (k, v) -> k.startsWith(NEXT) && v is Long && v > now }
            .keys.forEach { prefs.edit().remove(it).apply() }
        sync(context, Graph.store.accounts)
    }

    private fun next(account: SavedAccount): Long =
        nextDiaryTime(ZonedDateTime.now(), account.diaryMinute).toInstant().toEpochMilli()

    private fun alarms(context: Context) = context.getSystemService(AlarmManager::class.java)

    private fun setAlarm(context: Context, key: String, at: Long) {
        prefs(context).edit().putLong(NEXT + key, at).apply()
        alarms(context).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(context, key))
    }

    /** Adressen skiller alarmene til de ulike brukerne fra hverandre. */
    private fun alarmIntent(context: Context, key: String): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, DiaryReceiver::class.java)
            .setAction(DiaryReceiver.ACTION_REMIND)
            .setData(Uri.fromParts("diary", key, null)),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Alarmen har gått: sett opp neste dag, og sjekk om brukeren skal minnes på dagboken. */
    suspend fun fire(context: Context, key: String) {
        val account = Graph.store.accounts.firstOrNull { it.key == key && it.diaryOn } ?: return
        val due = prefs(context).getLong(NEXT + key, 0L)
        val now = System.currentTimeMillis()
        // Alarmen kan komme to ganger når den også starter appen; da er neste dag allerede satt opp
        if (due == 0L || now < due) return
        setAlarm(context, key, next(account))
        if (now - due > MAX_DELAY_MS) return
        try {
            check(context, account, due)
        } catch (_: Exception) {
            // Uten nett (eller for tregt): sjekk når telefonen er på nett igjen
            val request = OneTimeWorkRequestBuilder<DiaryWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInputData(workDataOf(DiaryWorker.KEY to key, DiaryWorker.DUE to due))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK + key, ExistingWorkPolicy.REPLACE, request)
        }
    }

    /** Nytt forsøk i bakgrunnen. Gir false hvis det bør prøves igjen. */
    suspend fun retry(context: Context, key: String, due: Long): Boolean {
        val account = Graph.store.accounts.firstOrNull { it.key == key && it.diaryOn } ?: return true
        if (System.currentTimeMillis() - due > MAX_DELAY_MS) return true
        return try {
            check(context, account, due)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun check(context: Context, account: SavedAccount, due: Long) {
        val since = Instant.ofEpochMilli(due).atZone(ZoneId.systemDefault()).minusDays(1).toInstant().toEpochMilli()
        // Husket i appen: direkte innlegg er ikke alltid med i listen fra instansen
        if (account.diaryPostedAt > since) return
        val posts = Graph.api.ownPostsFor(account)
        if (!hasPostedSince(posts, account.userId, since, account.diaryTag)) show(context, account)
    }

    /** Et innlegg er publisert fra appen: husk det hvis det teller som dagboknotat. */
    fun posted(key: String, status: Status) {
        val account = Graph.store.accounts.firstOrNull { it.key == key } ?: return
        if (hasPostedSince(listOf(status), account.userId, 0, account.diaryTag)) {
            Graph.store.updateAccount(key) { it.copy(diaryPostedAt = System.currentTimeMillis()) }
        }
    }

    /** Lagrer emneknaggen. Notater som er husket med en annen emneknagg, teller ikke lenger. */
    fun setTag(key: String, tag: String) {
        Graph.store.updateAccount(key) { if (it.diaryTag == tag) it else it.copy(diaryTag = tag, diaryPostedAt = 0) }
    }

    private fun show(context: Context, account: SavedAccount) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.diary_channel))
                .setDescription(context.getString(R.string.diary_channel_desc))
                .build(),
        )
        // Trykk åpner et nytt innlegg som denne brukeren
        val open = PendingIntent.getActivity(
            context,
            account.key.hashCode(),
            Intent(context, MainActivity::class.java)
                .setAction(MainActivity.ACTION_COMPOSE)
                .putExtra(Shortcuts.EXTRA_ACCOUNT, account.key)
                .putExtra(EXTRA_DIARY, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = if (account.diaryTag.isBlank()) context.getString(R.string.diary_text)
        else context.getString(R.string.diary_text_tag, account.diaryTag)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.diary_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .apply { if (Graph.store.accounts.size > 1) setSubText(account.handle) }
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            // Egen merkelapp, så den ikke erstatter timesoppsummeringen til samme bruker
            manager.notify(CHANNEL, account.key.hashCode(), notification)
        } catch (_: SecurityException) {
            // Tillatelsen er ikke gitt
        }
    }
}

/** Det brukeren skriver som emneknagg, uten «#», mellomrom og tegn som ikke kan være med. */
internal fun cleanTag(input: String): String = input.filter { it.isLetterOrDigit() || it == '_' }

/** Første gang klokken er [minute] minutter over midnatt etter [now]. */
internal fun nextDiaryTime(now: ZonedDateTime, minute: Int): ZonedDateTime {
    fun on(daysAhead: Long) = now.toLocalDate().plusDays(daysAhead).atTime(minute / 60, minute % 60).atZone(now.zone)
    return on(0).takeIf { it.isAfter(now) } ?: on(1)
}

/**
 * Om [posts] har et eget, nytt innlegg etter [since], med emneknaggen [tag] hvis den ikke er tom.
 * Delinger og svar til andre teller ikke.
 */
internal fun hasPostedSince(posts: List<Status>, userId: String?, since: Long, tag: String = ""): Boolean = posts.any { s ->
    s.reblog == null &&
        (tag.isBlank() || s.tags.any { it.name.equals(tag, ignoreCase = true) }) &&
        (s.inReplyToId == null || (userId != null && s.inReplyToAccountId == userId)) &&
        (epochMillis(s.createdAt) ?: 0L) > since
}

/** Tar imot alarmen, og setter alarmene opp igjen etter omstart, oppdatering og endret klokke. */
class DiaryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        when (intent.action) {
            ACTION_REMIND -> {
                val key = intent.data?.schemeSpecificPart ?: return
                val pending = goAsync()
                CoroutineScope(Dispatchers.Main).launch {
                    try {
                        DiaryReminder.fire(app, key)
                    } finally {
                        pending.finish()
                    }
                }
            }
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> DiaryReminder.clockChanged(app)
            // Omstart og oppdatering: Graph.init har allerede satt opp alarmene
        }
    }

    companion object {
        const val ACTION_REMIND = "app.feditastic.action.DIARY_REMIND"
    }
}

/** Sjekken når telefonen ikke var på nett da alarmen gikk. */
class DiaryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val key = inputData.getString(KEY) ?: return Result.success()
        return if (DiaryReminder.retry(applicationContext, key, inputData.getLong(DUE, 0L))) Result.success() else Result.retry()
    }

    companion object {
        const val KEY = "key"
        const val DUE = "due"
    }
}
