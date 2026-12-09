package com.rhythmx.app.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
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
import com.rhythmx.app.BuildConfig
import com.rhythmx.app.MainActivity
import com.rhythmx.app.R
import com.rhythmx.app.data.PreferencesStore
import com.rhythmx.app.data.RhythmXApi
import com.rhythmx.app.model.AppUpdateChecker
import com.rhythmx.app.model.AppUpdateMetadataDto
import com.rhythmx.app.model.BilingualNotificationCopy
import com.rhythmx.app.model.NotificationContentPlanner
import java.util.concurrent.TimeUnit

object RhythmNotifications {
  const val CHANNEL_UPDATES = "rhythmx_app_updates_v2"
  const val CHANNEL_DISCOVERY = "rhythmx_trending_mood_v2"
  const val EXTRA_NOTIF_ACTION = "rhythmx_notif_action"
  const val EXTRA_NOTIF_SONG_QUERY = "rhythmx_notif_song"
  const val ACTION_PERIODIC_ALARM = "com.rhythmx.app.ACTION_PERIODIC_NOTIF_ALARM"

  private const val NOTIFICATION_ID_UPDATE = 2001
  private const val NOTIFICATION_ID_DISCOVERY = 2002
  private const val PERIODIC_WORK_NAME = "rhythmx_periodic_notifications_v2"
  private const val CATCHUP_WORK_NAME = "rhythmx_catchup_notification_v1"
  private const val ALARM_REQUEST_CODE = 3091

  // Cooldown strictly smaller than scheduler period (3h) so WorkManager flex windows NEVER skip valid alerts
  private const val MIN_TRENDING_INTERVAL_MS = 2L * 3600_000L + 20L * 60_000L // 2h 20m
  private const val ALARM_INTERVAL_MS = 3L * 3600_000L // 3h

  fun hasNotificationPermission(ctx: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
        return false
      }
    }
    return NotificationManagerCompat.from(ctx).areNotificationsEnabled()
  }

  fun isBatteryUnrestricted(ctx: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
    val pm = ctx.getSystemService(PowerManager::class.java) ?: return true
    return pm.isIgnoringBatteryOptimizations(ctx.packageName)
  }

  fun ensureChannels(ctx: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
    val updateChannel = NotificationChannel(
      CHANNEL_UPDATES,
      "App Updates",
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = "Alerts when a new RhythmX APK release is available"
      lockscreenVisibility = Notification.VISIBILITY_PUBLIC
      enableLights(true)
    }
    val discoveryChannel = NotificationChannel(
      CHANNEL_DISCOVERY,
      "Trending & Mood Picks",
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = "Periodic trending hits & English/Hindi mood-boost reminders"
      lockscreenVisibility = Notification.VISIBILITY_PUBLIC
      enableLights(true)
    }
    nm.createNotificationChannel(updateChannel)
    nm.createNotificationChannel(discoveryChannel)
  }

  fun showUpdateAvailableNotification(
    ctx: Context,
    info: AppUpdateMetadataDto,
    force: Boolean = false,
  ): Boolean {
    if (!hasNotificationPermission(ctx)) return false
    val prefs = PreferencesStore(ctx)
    if (!force && !prefs.appUpdateNotificationsEnabled) return false
    if (!force && info.latestVersionCode <= prefs.lastNotifiedUpdateVersionCode) return false

    ensureChannels(ctx)
    val verLabel = info.latestVersionName.trim().let {
      if (it.startsWith("v", ignoreCase = true)) it else "v$it"
    }
    val intent = Intent(ctx, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(EXTRA_NOTIF_ACTION, "update")
    }
    val pi = PendingIntent.getActivity(
      ctx,
      2001,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(ctx, CHANNEL_UPDATES)
      .setSmallIcon(R.drawable.ic_notification_rhythmx)
      .setContentTitle("Update available")
      .setContentText("$verLabel • Tap to install new features on RhythmX")
      .setStyle(
        NotificationCompat.BigTextStyle()
          .bigText("Version $verLabel is ready to install — includes your latest playback & UI upgrades."),
      )
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setAutoCancel(true)
      .setOnlyAlertOnce(true)
      .setContentIntent(pi)
      .build()

    return runCatching {
      NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID_UPDATE, notification)
      if (!force && info.latestVersionCode > 0) {
        prefs.lastNotifiedUpdateVersionCode = info.latestVersionCode
      }
      true
    }.getOrDefault(false)
  }

  fun showDiscoveryOrMoodNotification(
    ctx: Context,
    copy: BilingualNotificationCopy,
  ): Boolean {
    if (!hasNotificationPermission(ctx)) return false
    ensureChannels(ctx)
    val intent = Intent(ctx, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(EXTRA_NOTIF_ACTION, copy.action)
      if (copy.songQuery.isNotBlank()) putExtra(EXTRA_NOTIF_SONG_QUERY, copy.songQuery)
    }
    val pi = PendingIntent.getActivity(
      ctx,
      2002 + Math.floorMod(copy.action.hashCode(), 50),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(ctx, CHANNEL_DISCOVERY)
      .setSmallIcon(R.drawable.ic_notification_rhythmx)
      .setContentTitle(copy.title)
      .setContentText(copy.body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(copy.body))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setAutoCancel(true)
      .setContentIntent(pi)
      .build()

    return runCatching {
      NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID_DISCOVERY, notification)
      true
    }.getOrDefault(false)
  }

  /**
   * Schedules both WorkManager periodic jobs (`UPDATE` policy replaces stale schedules) and an
   * OEM-resilient AlarmManager wake-up backup so Samsung One UI / Android 14+ delivers alerts reliably.
   */
  fun schedulePeriodicWork(ctx: Context) {
    val appCtx = ctx.applicationContext
    ensureChannels(appCtx)
    val constraints = Constraints.Builder()
      .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
      .build()

    val request = PeriodicWorkRequestBuilder<RhythmNotificationWorker>(4, TimeUnit.HOURS, 45, TimeUnit.MINUTES)
      .setInitialDelay(35, TimeUnit.MINUTES)
      .setConstraints(constraints)
      .build()

    WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
      PERIODIC_WORK_NAME,
      ExistingPeriodicWorkPolicy.UPDATE,
      request,
    )

    armNextAlarm(appCtx, delayMs = 35L * 60_000L)
  }

  /** Triggers an immediate background check if the periodic interval has elapsed (e.g., on app resume or alarm). */
  fun triggerDueWorkNow(ctx: Context) {
    val appCtx = ctx.applicationContext
    if (!hasNotificationPermission(appCtx)) return
    val prefs = PreferencesStore(appCtx)
    if (!prefs.appUpdateNotificationsEnabled && !prefs.trendingMoodNotificationsEnabled) return
    val work = OneTimeWorkRequestBuilder<RhythmNotificationWorker>().build()
    WorkManager.getInstance(appCtx).enqueueUniqueWork(
      CATCHUP_WORK_NAME,
      ExistingWorkPolicy.REPLACE,
      work,
    )
  }

  fun armNextAlarm(ctx: Context, delayMs: Long = ALARM_INTERVAL_MS) {
    val am = ctx.getSystemService(AlarmManager::class.java) ?: return
    val triggerAt = System.currentTimeMillis() + delayMs
    val pi = alarmPendingIntent(ctx)
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
      } else {
        am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
      }
    }
  }

  fun cancelPeriodicWork(ctx: Context) {
    val appCtx = ctx.applicationContext
    WorkManager.getInstance(appCtx).cancelUniqueWork(PERIODIC_WORK_NAME)
    WorkManager.getInstance(appCtx).cancelUniqueWork(CATCHUP_WORK_NAME)
    val am = appCtx.getSystemService(AlarmManager::class.java) ?: return
    runCatching { am.cancel(alarmPendingIntent(appCtx)) }
  }

  private fun alarmPendingIntent(ctx: Context): PendingIntent {
    val intent = Intent(ctx, RhythmNotificationReceiver::class.java).apply {
      action = ACTION_PERIODIC_ALARM
    }
    return PendingIntent.getBroadcast(
      ctx,
      ALARM_REQUEST_CODE,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  internal suspend fun executeCheckAndDispatch(ctx: Context) {
    if (!hasNotificationPermission(ctx)) return
    val prefs = PreferencesStore(ctx)
    val api = RhythmXApi(ctx)

    // 1. Check for App Updates silently
    if (prefs.appUpdateNotificationsEnabled) {
      val update = runCatching { api.fetchLatestAppRelease() }.getOrNull()
      if (AppUpdateChecker.isUpdateAvailable(BuildConfig.VERSION_CODE, update) && update != null) {
        showUpdateAvailableNotification(ctx, update, force = false)
      }
    }

    // 2. Periodically surface Hindi + English Trending & Mood-Boost notifications
    val now = System.currentTimeMillis()
    if (prefs.trendingMoodNotificationsEnabled && (now - prefs.lastTrendingNotifAtMs) >= MIN_TRENDING_INTERVAL_MS) {
      val cached = prefs.loadCachedCatalog()
      val trendingLive = runCatching {
        api.searchUnlimitedCatalog(query = "", category = "trending", limit = 14)
      }.getOrDefault(emptyList())
      val pool = if (trendingLive.isNotEmpty()) trendingLive + cached else cached
      val cycle = prefs.notificationCycleIndex
      val copy = NotificationContentPlanner.buildPeriodicMessage(cycle, pool)
      if (showDiscoveryOrMoodNotification(ctx, copy)) {
        prefs.notificationCycleIndex = (cycle + 1) % 4
        prefs.lastTrendingNotifAtMs = now
      }
    }
  }
}

class RhythmNotificationReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    val prefs = PreferencesStore(appCtx)
    if (!prefs.appUpdateNotificationsEnabled && !prefs.trendingMoodNotificationsEnabled) return
    when (intent?.action) {
      Intent.ACTION_BOOT_COMPLETED,
      Intent.ACTION_MY_PACKAGE_REPLACED, -> {
        RhythmNotifications.schedulePeriodicWork(appCtx)
      }
      RhythmNotifications.ACTION_PERIODIC_ALARM -> {
        RhythmNotifications.armNextAlarm(appCtx)
        RhythmNotifications.triggerDueWorkNow(appCtx)
      }
    }
  }
}

class RhythmNotificationWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    RhythmNotifications.executeCheckAndDispatch(applicationContext)
    return Result.success()
  }
}
