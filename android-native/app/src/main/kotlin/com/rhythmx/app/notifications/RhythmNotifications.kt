package com.rhythmx.app.notifications

import android.Manifest
import android.app.Notification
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
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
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
  const val CHANNEL_UPDATES = "rhythmx_app_updates_v1"
  const val CHANNEL_DISCOVERY = "rhythmx_trending_mood_v1"
  const val EXTRA_NOTIF_ACTION = "rhythmx_notif_action"
  const val EXTRA_NOTIF_SONG_QUERY = "rhythmx_notif_song"

  private const val NOTIFICATION_ID_UPDATE = 2001
  private const val NOTIFICATION_ID_DISCOVERY = 2002
  private const val PERIODIC_WORK_NAME = "rhythmx_periodic_notifications"

  fun hasNotificationPermission(ctx: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
        return false
      }
    }
    return NotificationManagerCompat.from(ctx).areNotificationsEnabled()
  }

  fun ensureChannels(ctx: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
    val updateChannel = NotificationChannel(
      CHANNEL_UPDATES,
      "App Updates",
      NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
      description = "Alerts when a new RhythmX APK release is available"
      lockscreenVisibility = Notification.VISIBILITY_PUBLIC
    }
    val discoveryChannel = NotificationChannel(
      CHANNEL_DISCOVERY,
      "Trending & Mood Picks",
      NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
      description = "New trending tracks & English/Hindi mood-boost reminders"
      lockscreenVisibility = Notification.VISIBILITY_PUBLIC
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
          .bigText("Version $verLabel is ready to install — includes your latest playback & feature updates."),
      )
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setAutoCancel(true)
      .setOnlyAlertOnce(true)
      .setContentIntent(pi)
      .build()

    runCatching {
      NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID_UPDATE, notification)
      if (!force && info.latestVersionCode > 0) {
        prefs.lastNotifiedUpdateVersionCode = info.latestVersionCode
      }
      true
    }.getOrDefault(false)
    return true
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
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setAutoCancel(true)
      .setContentIntent(pi)
      .build()

    return runCatching {
      NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID_DISCOVERY, notification)
      true
    }.getOrDefault(false)
  }

  fun schedulePeriodicWork(ctx: Context) {
    ensureChannels(ctx)
    val request = PeriodicWorkRequestBuilder<RhythmNotificationWorker>(6, TimeUnit.HOURS, 1, TimeUnit.HOURS)
      .setInitialDelay(3, TimeUnit.HOURS)
      .build()
    WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
      PERIODIC_WORK_NAME,
      ExistingPeriodicWorkPolicy.KEEP,
      request,
    )
  }

  fun cancelPeriodicWork(ctx: Context) {
    WorkManager.getInstance(ctx).cancelUniqueWork(PERIODIC_WORK_NAME)
  }
}

class RhythmNotificationWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val ctx = applicationContext
    if (!RhythmNotifications.hasNotificationPermission(ctx)) {
      return Result.success()
    }
    val prefs = PreferencesStore(ctx)
    val api = RhythmXApi(ctx)

    // 1. Check for App Updates in background
    if (prefs.appUpdateNotificationsEnabled) {
      val update = runCatching { api.fetchLatestAppRelease() }.getOrNull()
      if (AppUpdateChecker.isUpdateAvailable(BuildConfig.VERSION_CODE, update) && update != null) {
        RhythmNotifications.showUpdateAvailableNotification(ctx, update, force = false)
      }
    }

    // 2. Periodically surface Hindi + English Trending or Mood-Boost notifications
    val now = System.currentTimeMillis()
    val minIntervalMs = 6L * 3600_000L
    if (prefs.trendingMoodNotificationsEnabled && (now - prefs.lastTrendingNotifAtMs) >= minIntervalMs) {
      val cached = prefs.loadCachedCatalog()
      val fresh = if (cached.isEmpty()) {
        runCatching { api.fetchSongsIncremental {} }.getOrDefault(emptyList())
      } else {
        cached
      }
      val cycle = prefs.notificationCycleIndex
      val copy = NotificationContentPlanner.buildPeriodicMessage(cycle, fresh)
      if (RhythmNotifications.showDiscoveryOrMoodNotification(ctx, copy)) {
        prefs.notificationCycleIndex = (cycle + 1) % 4
        prefs.lastTrendingNotifAtMs = now
      }
    }

    return Result.success()
  }
}
