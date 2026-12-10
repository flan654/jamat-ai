package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.model.CheckInChannel
import com.example.data.model.MemoryCategory
import com.example.data.model.ScriptPreference
import com.example.data.model.StructuredMemory
import com.example.data.model.UserCompanionSettings
import com.example.data.repository.JamatRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

object CheckInPolicy {

    fun isWithinQuietHours(hourOfDay: Int, quietStart: Int, quietEnd: Int): Boolean {
        val h = ((hourOfDay % 24) + 24) % 24
        val start = quietStart.coerceIn(0, 23)
        val end = quietEnd.coerceIn(0, 23)
        if (start == end) return false
        return if (start < end) {
            h in start until end
        } else {
            h >= start || h < end
        }
    }

    fun shouldSendProactiveCheckIn(
        settings: UserCompanionSettings,
        nowMs: Long,
        currentHourOfDay: Int
    ): Boolean {
        if (!settings.checkInsEnabled) return false
        if (settings.unansweredCheckInCount > 0L) return false
        if (isWithinQuietHours(currentHourOfDay, settings.quietHoursStart.toInt(), settings.quietHoursEnd.toInt())) {
            return false
        }
        val freqMs = settings.checkInFrequencyHours.coerceIn(12L, 168L) * 3_600_000L
        if (settings.lastCheckInAtMs > 0L && (nowMs - settings.lastCheckInAtMs) < freqMs) {
            return false
        }
        if (settings.lastUserReplyAtMs > 0L && (nowMs - settings.lastUserReplyAtMs) < (freqMs / 2L)) {
            return false
        }
        return true
    }

    fun generateGentleCheckInMessage(
        settings: UserCompanionSettings,
        memories: List<StructuredMemory>
    ): Pair<String, String> {
        val filteredTopics = settings.checkInTopics.filter { topic ->
            settings.allowHealthFollowUps || !topic.contains("health", ignoreCase = true)
        }
        val chosenTopic = filteredTopics.firstOrNull() ?: "Everyday Life"

        val eligibleMemories = memories.filter { mem ->
            val cat = mem.categoryEnum()
            when {
                cat == MemoryCategory.HEALTH && !settings.allowHealthFollowUps -> false
                mem.sensitive && cat != MemoryCategory.PROJECT && cat != MemoryCategory.INTEREST -> false
                else -> true
            }
        }

        val topicMemory = eligibleMemories.firstOrNull { mem ->
            mem.categoryEnum() == MemoryCategory.PROJECT || mem.categoryEnum() == MemoryCategory.INTEREST
        }

        val useArabic = settings.scriptEnum() == ScriptPreference.ARABIC
        val message = if (topicMemory != null) {
            val snippet = topicMemory.summary.take(70)
            if (useArabic) {
                "السلام! غير بغيت نسولك بالخفيف: كيف غادي مع \"$snippet\"؟ خذ راحتك، وقتما بغيتي نهضرو راني هنا."
            } else {
                "Salam! Ghir bghit nsowlek bchwiya: kif ghadi m3a \"$snippet\"? Khod ra7tek, hna waqma bghiti t-hder."
            }
        } else {
            if (useArabic) {
                "السلام عليكم! نتمنى نهارك داز مزيان فموضوع \"$chosenTopic\". إلا بغيتي تشارك شي حاجة أو تتمرن فالدارجة، مرحبا وقتما ساليتي."
            } else {
                "Salam! Ntmna nharek daz mzyan. Ila bghiti t-hder chwiya 3la \"$chosenTopic\" wlla t-pratiqi darija, marhba waqma saliti."
            }
        }
        return chosenTopic to message
    }
}

object CheckInScheduler {
    const val WORK_NAME = "jamat_proactive_checkin_work"
    const val CHANNEL_ID = "jamat_checkins"

    fun syncSchedule(context: Context, settings: UserCompanionSettings) {
        val appContext = context.applicationContext
        val wm = WorkManager.getInstance(appContext)
        if (!settings.checkInsEnabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val intervalHours = settings.checkInFrequencyHours.coerceIn(12L, 168L)
        val request = PeriodicWorkRequestBuilder<CheckInWorker>(intervalHours, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        wm.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Jamat AI Gentle Check-Ins",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Optional check-in messages enabled by the user."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun postNotificationIfPermitted(context: Context, title: String, body: String): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureNotificationChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(1042, notification)
            true
        }.getOrDefault(false)
    }
}

class CheckInWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success()
        val repository = JamatRepository(applicationContext)
        val settings = runCatching { repository.getSettingsOnce(uid) }.getOrNull() ?: return Result.success()

        val nowMs = System.currentTimeMillis()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

        if (!CheckInPolicy.shouldSendProactiveCheckIn(settings, nowMs, hour)) {
            return Result.success()
        }

        val memories = if (settings.memoryEnabled) {
            runCatching { repository.observeMemories(uid).first() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val (topic, message) = CheckInPolicy.generateGentleCheckInMessage(settings, memories)
        val wantsOsNotification = settings.checkInChannelEnum() == CheckInChannel.IN_APP_AND_NOTIFICATION
        val postedNotification = if (wantsOsNotification) {
            CheckInScheduler.postNotificationIfPermitted(
                context = applicationContext,
                title = "Jamat AI · $topic",
                body = message
            )
        } else {
            false
        }

        repository.recordCheckInSent(
            messageText = message,
            topic = topic,
            channel = if (postedNotification) "NOTIFICATION" else "IN_APP",
            currentSettings = settings,
            nowMs = nowMs
        )
        return Result.success()
    }
}
