package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.blocking.BlockerPrefsStore
import kotlin.random.Random

object MotivationalNotificationScheduler {
    const val CHANNEL_ID = "foxus_motivation"
    const val OWNER_PAYMENT_CHANNEL_ID = "foxus_owner_payments"
    const val APP_UPDATE_CHANNEL_ID = "foxus_updates"
    private const val NOTIFICATION_BASE_ID = 4200
    private const val OWNER_PAYMENT_NOTIF_BASE_ID = 7700
    private const val APP_UPDATE_NOTIF_ID = 9101
    private const val REQUEST_CODE = 42099
    private const val INTERVAL_MS = 6L * 60L * 60L * 1000L // Every ~6 hours

    private val MOTIVATIONAL_QUOTES = listOf(
        "Your future rank is built today 🌱" to "Put distractions in FoXus and plant a 25-minute deep work tree.",
        "Dopamine detox time 🛡️" to "Skip Shorts & Reels right now. One focused chapter puts you ahead of thousands.",
        "Ekuu is cheering for you ✨" to "Show up even on low-motivation days. Consistency beats intensity.",
        "Protect your peaceful mind 🌲" to "Open FoXus, lock distracting apps, and finish one meaningful study block.",
        "Small daily wins compound 🚀" to "25 focused minutes right now grows your digital forest and clears exam stress."
    )

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "FoXus Motivation & Study Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Inspiring focus reminders & motivational nudges to stay off distractions."
                }
                nm.createNotificationChannel(channel)
            }
            if (nm.getNotificationChannel(OWNER_PAYMENT_CHANNEL_ID) == null) {
                val ownerChannel = NotificationChannel(
                    OWNER_PAYMENT_CHANNEL_ID,
                    "FoXus Owner Payment Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Instant heads-up alerts whenever a user submits a PRO payment for approval."
                }
                nm.createNotificationChannel(ownerChannel)
            }
            if (nm.getNotificationChannel(APP_UPDATE_CHANNEL_ID) == null) {
                val updateChannel = NotificationChannel(
                    APP_UPDATE_CHANNEL_ID,
                    "FoXus App Updates",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts whenever a new FoXus app update is pushed."
                }
                nm.createNotificationChannel(updateChannel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun schedulePeriodic(context: Context) {
        ensureChannel(context)
        if (!BlockerPrefsStore.isMotivationalNotificationsEnabled(context)) {
            cancel(context)
            return
        }
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildReceiverPendingIntent(context)
        // First trigger in 15 minutes, then repeat every 6 hours cleanly
        val firstTrigger = System.currentTimeMillis() + 15L * 60L * 1000L
        am.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            firstTrigger,
            INTERVAL_MS,
            pi
        )
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(buildReceiverPendingIntent(context))
    }

    fun postMotivationalNotificationNow(context: Context) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val (title, body) = MOTIVATIONAL_QUOTES[Random.nextInt(MOTIVATIONAL_QUOTES.size)]
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIFICATION_BASE_ID + Random.nextInt(50), notification)
    }

    fun postOwnerPaymentAlertNotification(
        context: Context,
        customerName: String,
        customerEmail: String,
        amountInr: Int,
        planLabel: String,
        utrNumber: String
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            88,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "New FoXus PRO Payment: ₹$amountInr ($planLabel)"
        val body = "${customerName.ifBlank { customerEmail }} paid via UTR $utrNumber. Tap to Approve & grant PRO instantly."
        val notification = NotificationCompat.Builder(context, OWNER_PAYMENT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(OWNER_PAYMENT_NOTIF_BASE_ID + (utrNumber.hashCode() and 0xFF), notification)
    }

    fun postAppUpdateNotification(
        context: Context,
        versionName: String,
        releaseNotes: String
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            91,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "FoXus Update v${versionName.ifBlank { "New" }} Available"
        val body = releaseNotes.ifBlank { "Tap to open FoXus and install the new update." }
        val notification = NotificationCompat.Builder(context, APP_UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(APP_UPDATE_NOTIF_ID, notification)
    }

    private fun buildReceiverPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MotivationalNotificationReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class MotivationalNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            MotivationalNotificationScheduler.schedulePeriodic(context)
            return
        }
        if (BlockerPrefsStore.isMotivationalNotificationsEnabled(context)) {
            MotivationalNotificationScheduler.postMotivationalNotificationNow(context)
        }
    }
}
