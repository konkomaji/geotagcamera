package com.geotagcamera.geotagginglocationonphoto.support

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
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.geotagcamera.geotagginglocationonphoto.MainActivity
import com.geotagcamera.geotagginglocationonphoto.R
import java.util.concurrent.TimeUnit

/**
 * Checks, every few hours and only while a conversation is open, whether the
 * developer answered one of the user's reports, and shows a notification if
 * so. No Google services (works in the F-Droid build), only when a network is
 * available, and it unschedules itself once nothing is left to watch.
 */
class ReplyCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result =
        when (val outcome = ReportThreads.refresh(applicationContext)) {
            is ReportThreads.Outcome.Checked -> {
                outcome.newlyAnswered.forEach { notifyAnswered(applicationContext, it) }
                Result.success()
            }
            ReportThreads.Outcome.Offline -> Result.retry()
            is ReportThreads.Outcome.Rejected -> Result.success() // rate limited or refused: next period
        }

    companion object {
        private const val PERIODIC = "report-reply-check"
        private const val NOW = "report-reply-check-now"
        const val CHANNEL = "report_replies"
        /** MainActivity reads this extra and opens that conversation. */
        const val EXTRA_THREAD = "open_report_thread"

        /** Keeps the periodic check scheduled exactly while some conversation is open. */
        fun sync(context: Context) {
            val wm = WorkManager.getInstance(context.applicationContext)
            val now = System.currentTimeMillis()
            if (ReportThreads.all(context).any { it.watched(now) }) {
                val request = PeriodicWorkRequestBuilder<ReplyCheckWorker>(6, TimeUnit.HOURS, 1, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .setInitialDelay(1, TimeUnit.HOURS)
                    .build()
                wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
            } else {
                wm.cancelUniqueWork(PERIODIC)
            }
        }

        /** A one-off check, e.g. when the app is opened. */
        fun checkSoon(context: Context) {
            val now = System.currentTimeMillis()
            if (ReportThreads.all(context).none { it.watched(now) }) return
            val request = OneTimeWorkRequestBuilder<ReplyCheckWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, request)
        }

        fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val channel = NotificationChannel(CHANNEL, "Answers to your reports", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "When the developer answers a problem report or idea you sent"
            }
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }

        fun notifyAnswered(context: Context, thread: ReportThreads.Thread) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            createChannel(context)
            val open = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_THREAD, thread.id)
            val pending = PendingIntent.getActivity(
                context, thread.id.hashCode(), open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val latest = thread.messages.lastOrNull { it.fromDeveloper }?.text.orEmpty()
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_reply)
                .setContentTitle("The developer answered your report")
                .setContentText(latest.ifBlank { thread.title })
                .setStyle(NotificationCompat.BigTextStyle().bigText(latest.ifBlank { thread.title }))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(thread.id.hashCode(), n) }
        }
    }
}
