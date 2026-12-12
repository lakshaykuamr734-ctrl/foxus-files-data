package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.FocusForestDatabase
import com.example.data.local.entity.FocusScheduleEntity
import com.example.domain.planner.StudyPlannerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

object ScheduleAlarmScheduler {
    const val CHANNEL_ID = "foxus_schedule_alarms"
    private const val PREFS_ALARM_GUARD = "foxus_schedule_alarm_guard"
    const val ACTION_TRIGGER_SCHEDULE_ALARM = "com.example.foxus.TRIGGER_SCHEDULE_ALARM"
    const val ACTION_STOP_SCHEDULE_ALARM = "com.example.foxus.STOP_SCHEDULE_ALARM"
    const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
    const val EXTRA_SCHEDULE_TITLE = "extra_schedule_title"
    const val EXTRA_SCHEDULE_SUBJECT = "extra_schedule_subject"
    const val EXTRA_SCHEDULE_DURATION = "extra_schedule_duration"
    const val EXTRA_SCHEDULE_MODE = "extra_schedule_mode"
    const val EXTRA_SCHEDULE_PROFILE = "extra_schedule_profile"
    private const val NOTIF_BASE_ID = 6400

    @Volatile
    private var activeMediaPlayer: MediaPlayer? = null
    @Volatile
    private var autoStopJob: Job? = null

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return runCatching { am.canScheduleExactAlarms() }.getOrDefault(false)
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(true)
    }

    fun buildExactAlarmSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }
    }

    fun buildNotificationSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }
    }

    fun buildBatteryOptimizationSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }

    fun formatTimeRange12h(startHour: Int, startMinute: Int, durationMinutes: Int): String {
        val startTotal = (startHour.coerceIn(0, 23) * 60) + startMinute.coerceIn(0, 59)
        val endTotal = (startTotal + durationMinutes.coerceAtLeast(1)) % (24 * 60)
        return "${format12h(startTotal / 60, startTotal % 60)} - ${format12h(endTotal / 60, endTotal % 60)}"
    }

    private fun format12h(hour24: Int, minute: Int): String {
        val amPm = if (hour24 < 12) "AM" else "PM"
        val h12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%02d:%02d %s", h12, minute, amPm)
    }

    fun formatStartsInCountdown(schedule: FocusScheduleEntity, nowMs: Long = System.currentTimeMillis()): String {
        if (!schedule.isEnabled) return "Paused"
        val nextMs = computeNextTriggerMillis(schedule, nowMs) ?: return "Completed"
        val diffMin = ((nextMs - nowMs).coerceAtLeast(0L) / 60_000L)
        return when {
            diffMin < 1L -> "Starts soon"
            diffMin < 60L -> "Starts in ${diffMin}m"
            diffMin < 24L * 60L -> "Starts in ${diffMin / 60L}h"
            else -> "Starts in ${diffMin / (24L * 60L)}d"
        }
    }

    internal fun shouldAllowTrigger(context: Context, scheduleId: Long, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (scheduleId <= 0L) return true
        val prefs = context.getSharedPreferences(PREFS_ALARM_GUARD, Context.MODE_PRIVATE)
        val key = "last_fired_$scheduleId"
        val lastFired = prefs.getLong(key, 0L)
        if (lastFired > 0L && kotlin.math.abs(nowMs - lastFired) < 45_000L) {
            return false
        }
        prefs.edit().putLong(key, nowMs).apply()
        return true
    }

    fun rescheduleAll(context: Context, schedules: List<FocusScheduleEntity>) {
        schedules.forEach { sc ->
            if (sc.isEnabled) {
                scheduleAlarm(context, sc)
            } else {
                cancelAlarm(context, sc.id)
            }
        }
    }

    fun ensureAlarmChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "FoXus Study Schedule Alarms",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Ringing study schedule alarms so you never miss a planned focus session."
                    setSound(alarmSound, audioAttrs)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0L, 500L, 250L, 500L, 250L, 500L)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    /**
     * Computes exact next trigger epoch milliseconds for either a specific date (`YYYY-MM-DD`)
     * or a weekly recurring schedule. Returns null if disabled or one-time date is already past.
     */
    fun computeNextTriggerMillis(schedule: FocusScheduleEntity, nowMs: Long = System.currentTimeMillis()): Long? {
        if (!schedule.isEnabled) return null
        val hour = schedule.startHour.coerceIn(0, 23)
        val minute = schedule.startMinute.coerceIn(0, 59)

        val dateKey = schedule.scheduledDateKey.trim()
        if (dateKey.isNotBlank()) {
            val cal = StudyPlannerEngine.parseDateKeyToCalendar(dateKey).apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return if (cal.timeInMillis > nowMs + 1000L) cal.timeInMillis else null
        }

        val allowedTags = schedule.daysOfWeek
            .split(",")
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.isNotBlank() }
        val isDaily = allowedTags.isEmpty() || allowedTags.contains("daily")
        val candidate = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        for (offsetDays in 0..7) {
            val cal = (candidate.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offsetDays)
            }
            if (cal.timeInMillis <= nowMs + 1000L) continue
            val tag = StudyPlannerEngine.shortWeekdayTag(StudyPlannerEngine.formatCalendarToKey(cal)).lowercase(Locale.US)
            if (isDaily || tag in allowedTags) {
                return cal.timeInMillis
            }
        }
        return null
    }

    fun scheduleAlarm(context: Context, schedule: FocusScheduleEntity) {
        ensureAlarmChannel(context)
        cancelAlarm(context, schedule.id)
        val triggerAt = computeNextTriggerMillis(schedule) ?: return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val alarmIntent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_SCHEDULE_ALARM
            putExtra(EXTRA_SCHEDULE_ID, schedule.id)
            putExtra(EXTRA_SCHEDULE_TITLE, schedule.title)
            putExtra(EXTRA_SCHEDULE_SUBJECT, schedule.subjectTag)
            putExtra(EXTRA_SCHEDULE_DURATION, schedule.durationMinutes)
            putExtra(EXTRA_SCHEDULE_MODE, schedule.mode)
            putExtra(EXTRA_SCHEDULE_PROFILE, schedule.timerProfile)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            (schedule.id.toInt() and 0x7FFF) + 5000,
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = PendingIntent.getActivity(
            context,
            (schedule.id.toInt() and 0x7FFF) + 9000,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_SCHEDULE_ID, schedule.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, showIntent), pi)
            }
        } catch (_: SecurityException) {
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }
    }

    fun cancelAlarm(context: Context, scheduleId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_SCHEDULE_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            (scheduleId.toInt() and 0x7FFF) + 5000,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
        }
    }

    fun startRingingSoundAndVibrate(context: Context) {
        stopRingingSound()
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = true
                prepare()
                start()
            }
            activeMediaPlayer = player
            autoStopJob?.cancel()
            autoStopJob = CoroutineScope(Dispatchers.Default).launch {
                delay(45_000L)
                stopRingingSound()
            }
        }
        runCatching {
            @Suppress("DEPRECATION")
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 300, 600, 300), -1))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(longArrayOf(0, 600, 300, 600), -1)
            }
        }
    }

    fun stopRingingSound(context: Context? = null, scheduleId: Long? = null) {
        autoStopJob?.cancel()
        autoStopJob = null
        runCatching {
            activeMediaPlayer?.stop()
            activeMediaPlayer?.release()
        }
        activeMediaPlayer = null
        if (context != null && scheduleId != null) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(NOTIF_BASE_ID + (scheduleId.toInt() and 0xFF))
        }
    }
}

class ScheduleAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val dao = FocusForestDatabase.getInstance(context).studentProductivityDao()
                    dao.getEnabledSchedulesSync().forEach { sc ->
                        ScheduleAlarmScheduler.scheduleAlarm(context, sc)
                    }
                } catch (_: Exception) {
                } finally {
                    pending.finish()
                }
            }
            return
        }

        val scheduleId = intent.getLongExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_ID, 0L)
        if (action == ScheduleAlarmScheduler.ACTION_STOP_SCHEDULE_ALARM) {
            ScheduleAlarmScheduler.stopRingingSound(context, scheduleId)
            return
        }

        if (action == ScheduleAlarmScheduler.ACTION_TRIGGER_SCHEDULE_ALARM) {
            if (!ScheduleAlarmScheduler.shouldAllowTrigger(context, scheduleId)) {
                return
            }
            ScheduleAlarmScheduler.ensureAlarmChannel(context)
            ScheduleAlarmScheduler.startRingingSoundAndVibrate(context)

            val title = intent.getStringExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_TITLE).orEmpty().ifBlank { "Scheduled Focus" }
            val subject = intent.getStringExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_SUBJECT).orEmpty().ifBlank { "Deep Study" }
            val duration = intent.getIntExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_DURATION, 45).coerceAtLeast(1)
            val mode = intent.getStringExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_MODE).orEmpty().ifBlank { "PLACEMENT" }
            val profile = intent.getStringExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_PROFILE).orEmpty().ifBlank { "STANDARD" }

            val startIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_ID, scheduleId)
                putExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_TITLE, title)
                putExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_SUBJECT, subject)
                putExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_DURATION, duration)
                putExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_MODE, mode)
                putExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_PROFILE, profile)
            }
            val startPi = PendingIntent.getActivity(
                context,
                (scheduleId.toInt() and 0x7FFF) + 12000,
                startIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val stopIntent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
                this.action = ScheduleAlarmScheduler.ACTION_STOP_SCHEDULE_ALARM
                putExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_ID, scheduleId)
            }
            val stopPi = PendingIntent.getBroadcast(
                context,
                (scheduleId.toInt() and 0x7FFF) + 14000,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val modeLabel = buildString {
                if (profile.equals("POMODORO", ignoreCase = true)) append("Pomodoro · ")
                append(if (mode.equals("STANDARD", ignoreCase = true)) "Standard" else "Placement")
            }

            if (MotivationalNotificationScheduler.hasNotificationPermission(context)) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val notif = NotificationCompat.Builder(context, ScheduleAlarmScheduler.CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle("Study Alarm: $title")
                    .setContentText("$duration min · $modeLabel ($subject). Tap to begin scheduled timer now!")
                    .setStyle(
                        NotificationCompat.BigTextStyle()
                            .bigText("It's time for $title ($subject)!\nDuration: $duration minutes | Mode: $modeLabel.\nTap Start Session to run your exact timer.")
                    )
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .setFullScreenIntent(startPi, true)
                    .setContentIntent(startPi)
                    .setOngoing(true)
                    .addAction(0, "Start ${duration}m Session", startPi)
                    .addAction(0, "Stop Alarm", stopPi)
                    .build()
                notif.flags = notif.flags or android.app.Notification.FLAG_INSISTENT
                nm?.notify(6400 + (scheduleId.toInt() and 0xFF), notif)
            }

            // Reschedule recurring weekly alarm for its next occurrence cleanly
            if (scheduleId > 0L) {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val dao = FocusForestDatabase.getInstance(context).studentProductivityDao()
                        dao.findScheduleById(scheduleId)?.let { sc ->
                            if (sc.scheduledDateKey.isBlank() && sc.isEnabled) {
                                ScheduleAlarmScheduler.scheduleAlarm(context, sc)
                            }
                        }
                    } catch (_: Exception) {
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}
