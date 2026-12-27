package dev.pages.babaipo

import android.Manifest
import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.pages.babaipo.data.AlertChoices
import dev.pages.babaipo.data.DueReminder
import dev.pages.babaipo.data.FirestoreIpoRepository
import dev.pages.babaipo.data.Reminder
import dev.pages.babaipo.data.dueReminders
import dev.pages.babaipo.data.withoutPast
import kotlinx.coroutines.CancellationException
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

const val EXTRA_IPO = "ipo"
private const val CHANNEL = "reminders"

val Context.alertPrefs: SharedPreferences get() = getSharedPreferences("alerts", Context.MODE_PRIVATE)

fun SharedPreferences.alertChoices() = AlertChoices(
    followed = getStringSet("followed", null).orEmpty().toSet(),
    reminders = Reminder.entries.filter { getBoolean(it.name, true) }.toSet(),
)

fun Context.notificationsOn() = getSystemService(NotificationManager::class.java).let {
    it.areNotificationsEnabled() && it.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
}

/** Runs every 6 hours, even when the app is closed: sends reminders, then updates the app. */
class BackgroundCheck(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        // One failing must not stop the other. The next run tries again.
        attempt { sendReminders() }
        attempt { updateQuietly() }
        return Result.success()
    }

    private suspend fun attempt(block: suspend () -> Unit) = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
    }

    private suspend fun sendReminders() {
        val now = LocalDateTime.now()
        val prefs = applicationContext.alertPrefs
        val choices = prefs.alertChoices()
        if (now.hour !in 8..21 || choices.followed.isEmpty() || !applicationContext.notificationsOn()) return
        val sent = prefs.getStringSet("sent", null).orEmpty().withoutPast(now.toLocalDate())
        val due = dueReminders(FirestoreIpoRepository().load().ipos, choices, sent, now.toLocalDate())
        due.forEach { applicationContext.notify(it) }
        prefs.edit().putStringSet("sent", sent + due.flatMap { it.keys }).apply()
    }

    private suspend fun updateQuietly() {
        val context = applicationContext
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !context.packageManager.canRequestPackageInstalls()) return
        val version = Updates.newer() ?: return
        val apk = Updates.download(context, version)
        // Installing closes the app, so never do it while someone is using it.
        val state = RunningAppProcessInfo().also(ActivityManager::getMyMemoryState)
        if (state.importance > RunningAppProcessInfo.IMPORTANCE_VISIBLE) Updates.installQuietly(context, apk)
    }

    companion object {
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "check",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<BackgroundCheck>(6, TimeUnit.HOURS).build(),
            )
        }
    }
}

fun Context.createReminderChannel() = getSystemService(NotificationManager::class.java)
    .createNotificationChannel(NotificationChannel(CHANNEL, "IPO reminders", NotificationManager.IMPORTANCE_DEFAULT))

internal fun Context.notify(due: DueReminder) {
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    createReminderChannel()
    val id = due.ipo.id.hashCode()
    val open = Intent(this, MainActivity::class.java).putExtra(EXTRA_IPO, due.ipo.id)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    val notification = Notification.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_bell_filled)
        .setContentTitle(due.ipo.name)
        .setContentText(due.text)
        .setAutoCancel(true)
        .setContentIntent(PendingIntent.getActivity(this, id, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        .build()
    getSystemService(NotificationManager::class.java).notify(id, notification)
}
