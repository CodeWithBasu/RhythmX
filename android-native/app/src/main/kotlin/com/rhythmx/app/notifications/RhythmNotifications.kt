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
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import com.rhythmx.app.model.LaunchNotificationCopy
import com.rhythmx.app.model.NotificationContentPlanner
import com.rhythmx.app.model.PlayLaunchCountdownPlanner
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request

object RhythmNotifications {
  const val CHANNEL_UPDATES = "rhythmx_app_updates_v2"
  const val CHANNEL_DISCOVERY = "rhythmx_trending_mood_v2"
  const val EXTRA_NOTIF_ACTION = "rhythmx_notif_action"
  const val EXTRA_NOTIF_SONG_QUERY = "rhythmx_notif_song"
  const val ACTION_PERIODIC_ALARM = "com.rhythmx.app.ACTION_PERIODIC_NOTIF_ALARM"

  private const val NOTIFICATION_ID_UPDATE = 2001
  private const val NOTIFICATION_ID_DISCOVERY = 2002
  private const val NOTIFICATION_ID_PLAY_LAUNCH = 2003
  private const val PERIODIC_WORK_NAME = "rhythmx_periodic_notifications_v2"
  private const val CATCHUP_WORK_NAME = "rhythmx_catchup_notification_v1"
  private const val ALARM_REQUEST_CODE = 3091

  // Cooldown strictly smaller than alarm interval (60m) so Doze jitter never skips due alerts
  private const val MIN_TRENDING_INTERVAL_MS = 45L * 60_000L // 45m
  private const val ALARM_INTERVAL_MS = 60L * 60_000L // 60m
  private const val INITIAL_FIRST_ALARM_MS = 2L * 60_000L // 2m initial wake-up after opt-in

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
      .setDefaults(NotificationCompat.DEFAULT_ALL)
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
    artwork: Bitmap? = null,
    slotOffset: Int = 0,
  ): Boolean {
    if (!hasNotificationPermission(ctx)) return false
    ensureChannels(ctx)
    val intent = Intent(ctx, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(EXTRA_NOTIF_ACTION, copy.action)
      if (copy.songQuery.isNotBlank()) putExtra(EXTRA_NOTIF_SONG_QUERY, copy.songQuery)
    }
    val uniqueKey = copy.songKey.ifBlank { "${copy.action}:${copy.songQuery}:${copy.title}" }
    val pi = PendingIntent.getActivity(
      ctx,
      4100 + Math.floorMod(uniqueKey.hashCode(), 400),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val builder = NotificationCompat.Builder(ctx, CHANNEL_DISCOVERY)
      .setSmallIcon(R.drawable.ic_notification_rhythmx)
      .setContentTitle(copy.title)
      .setContentText(copy.body)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setDefaults(NotificationCompat.DEFAULT_ALL)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setGroup("rhythmx_discovery_alerts")
      .setAutoCancel(true)
      .setContentIntent(pi)
      .addAction(R.drawable.ic_notification_rhythmx, "Play Now", pi)

    if (artwork != null) {
      builder.setLargeIcon(artwork)
      builder.setStyle(
        NotificationCompat.BigPictureStyle()
          .bigPicture(artwork)
          .bigLargeIcon(null as Bitmap?)
          .setBigContentTitle(copy.title)
          .setSummaryText(copy.body),
      )
    } else {
      builder.setStyle(NotificationCompat.BigTextStyle().bigText(copy.body))
    }

    val notification = builder.build()
    val notifId = NOTIFICATION_ID_DISCOVERY + Math.floorMod(slotOffset, 4)

    return runCatching {
      NotificationManagerCompat.from(ctx).notify(notifId, notification)
      true
    }.getOrDefault(false)
  }

  fun showPlayLaunchCountdownNotification(
    ctx: Context,
    copy: LaunchNotificationCopy,
    force: Boolean = false,
  ): Boolean {
    if (!hasNotificationPermission(ctx)) return false
    val prefs = PreferencesStore(ctx)
    if (!force && !prefs.appUpdateNotificationsEnabled && !prefs.trendingMoodNotificationsEnabled) return false
    if (!force && prefs.lastLaunchNotifTag == copy.tag) return false

    ensureChannels(ctx)
    val intent = Intent(ctx, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(EXTRA_NOTIF_ACTION, copy.action)
    }
    val pi = PendingIntent.getActivity(
      ctx,
      2003,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(ctx, CHANNEL_UPDATES)
      .setSmallIcon(R.drawable.ic_notification_rhythmx)
      .setContentTitle(copy.title)
      .setContentText(copy.body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(copy.body))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setDefaults(NotificationCompat.DEFAULT_ALL)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setAutoCancel(true)
      .setOnlyAlertOnce(!force)
      .setContentIntent(pi)
      .build()

    return runCatching {
      NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID_PLAY_LAUNCH, notification)
      if (!force) prefs.lastLaunchNotifTag = copy.tag
      true
    }.getOrDefault(false)
  }

  /**
   * Preserves active WorkManager periodic cadence (`KEEP` never resets the timer on resume) and
   * arms a non-resetting AlarmManager backup so Samsung One UI / Android 14+ delivers alerts reliably.
   */
  fun schedulePeriodicWork(ctx: Context, forceReschedule: Boolean = false) {
    val appCtx = ctx.applicationContext
    ensureChannels(appCtx)
    val constraints = Constraints.Builder()
      .setRequiredNetworkType(NetworkType.CONNECTED)
      .build()

    val request = PeriodicWorkRequestBuilder<RhythmNotificationWorker>(2, TimeUnit.HOURS, 30, TimeUnit.MINUTES)
      .setInitialDelay(15, TimeUnit.MINUTES)
      .setConstraints(constraints)
      .build()

    WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
      PERIODIC_WORK_NAME,
      if (forceReschedule) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
      request,
    )

    armNextAlarmIfNeeded(appCtx, forceReschedule = forceReschedule)
  }

  /** Triggers an immediate background check only when a notification window has actually elapsed. */
  fun triggerDueWorkNow(ctx: Context, force: Boolean = false) {
    val appCtx = ctx.applicationContext
    if (!hasNotificationPermission(appCtx)) return
    val prefs = PreferencesStore(appCtx)
    if (!prefs.appUpdateNotificationsEnabled && !prefs.trendingMoodNotificationsEnabled) return
    val elapsed = System.currentTimeMillis() - prefs.lastTrendingNotifAtMs
    // On fresh install (lastTrendingNotifAtMs == 0L), let the 2-minute background alarm fire naturally off-screen
    if (!force && (prefs.lastTrendingNotifAtMs <= 0L || elapsed < MIN_TRENDING_INTERVAL_MS)) return
    val constraints = Constraints.Builder()
      .setRequiredNetworkType(NetworkType.CONNECTED)
      .build()
    val work = OneTimeWorkRequestBuilder<RhythmNotificationWorker>()
      .setConstraints(constraints)
      .build()
    WorkManager.getInstance(appCtx).enqueueUniqueWork(
      CATCHUP_WORK_NAME,
      if (force) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
      work,
    )
  }

  fun armNextAlarmIfNeeded(ctx: Context, forceReschedule: Boolean = false) {
    val appCtx = ctx.applicationContext
    val prefs = PreferencesStore(appCtx)
    if (!prefs.appUpdateNotificationsEnabled && !prefs.trendingMoodNotificationsEnabled) return

    val now = System.currentTimeMillis()
    val scheduledAt = prefs.nextNotificationAlarmAtMs
    // Do NOT overwrite an upcoming valid alarm on every resume / foreground transition
    if (!forceReschedule && scheduledAt > now + 30_000L && (scheduledAt - now) <= ALARM_INTERVAL_MS + 10L * 60_000L) {
      return
    }

    val delayMs = when {
      prefs.lastTrendingNotifAtMs == 0L -> INITIAL_FIRST_ALARM_MS
      else -> {
        val elapsed = (now - prefs.lastTrendingNotifAtMs).coerceAtLeast(0L)
        if (elapsed >= ALARM_INTERVAL_MS) 90_000L
        else (ALARM_INTERVAL_MS - elapsed).coerceIn(90_000L, ALARM_INTERVAL_MS)
      }
    }

    val am = appCtx.getSystemService(AlarmManager::class.java) ?: return
    val triggerAt = now + delayMs
    val pi = alarmPendingIntent(appCtx)
    runCatching {
      val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
      if (canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
      } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
      } else {
        am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
      }
      prefs.nextNotificationAlarmAtMs = triggerAt
    }
  }

  fun cancelPeriodicWork(ctx: Context) {
    val appCtx = ctx.applicationContext
    PreferencesStore(appCtx).nextNotificationAlarmAtMs = 0L
    WorkManager.getInstance(appCtx).cancelUniqueWork(PERIODIC_WORK_NAME)
    WorkManager.getInstance(appCtx).cancelUniqueWork(CATCHUP_WORK_NAME)
    val am = appCtx.getSystemService(AlarmManager::class.java) ?: return
    runCatching { am.cancel(alarmPendingIntent(appCtx)) }
  }

  fun diagnosticScheduleSummary(ctx: Context): String {
    val prefs = PreferencesStore(ctx)
    val now = System.currentTimeMillis()
    val lastText = if (prefs.lastTrendingNotifAtMs <= 0L) {
      "Last alert: Pending first ping"
    } else {
      val minsAgo = ((now - prefs.lastTrendingNotifAtMs).coerceAtLeast(0L) / 60_000L)
      if (minsAgo < 1L) "Last alert: Just now" else "Last alert: ${minsAgo}m ago"
    }
    val nextText = if (!prefs.appUpdateNotificationsEnabled && !prefs.trendingMoodNotificationsEnabled) {
      "Next alert: Paused"
    } else if (prefs.nextNotificationAlarmAtMs > now) {
      val minsLeft = ((prefs.nextNotificationAlarmAtMs - now) / 60_000L).coerceAtLeast(1L)
      "Next alarm: in ~${minsLeft}m"
    } else {
      "Next alarm: Armed"
    }
    return "$lastText • $nextText"
  }

  private fun alarmPendingIntent(ctx: Context): PendingIntent {
    val intent = Intent(ctx, RhythmAlarmReceiver::class.java).apply {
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
    val api = RhythmXApi.sharedInstance(ctx)

    // 1. Check for self-hosted APK updates only in `direct` distribution builds
    if (BuildConfig.ALLOW_SELF_UPDATE_APK && prefs.appUpdateNotificationsEnabled) {
      val update = withTimeoutOrNull(3_200L) {
        runCatching { api.fetchLatestAppRelease() }.getOrNull()
      }
      if (AppUpdateChecker.isUpdateAvailable(BuildConfig.VERSION_CODE, update) && update != null) {
        showUpdateAvailableNotification(ctx, update, force = false)
      }
    }

    // 1.5. Scheduled Play Store launch countdown (Jan 1 -> Feb 11 Maa Saraswati Puja 2027)
    PlayLaunchCountdownPlanner.buildScheduledMessage(System.currentTimeMillis())?.let { launchCopy ->
      showPlayLaunchCountdownNotification(ctx, launchCopy, force = false)
    }

    // 2. Periodically surface fresh Hindi / English / Punjabi / Odia Trending & Followed Artist notifications
    dispatchFreshTrendingNotificationNow(ctx, force = false)
  }

  /**
   * Fetches fresh live category tracks + followed-artist picks (`nocache = true`), filters against
   * the seen `recentNotifiedSongKeys` window and `lastNotifiedArtistName`, downloads cover art,
   * and posts an actionable trending notification that never repeats back-to-back.
   */
  suspend fun dispatchFreshTrendingNotificationNow(
    ctx: Context,
    force: Boolean = false,
  ): Boolean {
    if (!hasNotificationPermission(ctx)) return false
    val appCtx = ctx.applicationContext
    val prefs = PreferencesStore(appCtx)
    val now = System.currentTimeMillis()
    val elapsed = if (prefs.lastTrendingNotifAtMs <= 0L) Long.MAX_VALUE else (now - prefs.lastTrendingNotifAtMs)
    if (!force && (!prefs.trendingMoodNotificationsEnabled || elapsed < MIN_TRENDING_INTERVAL_MS)) {
      return false
    }

    val api = RhythmXApi.sharedInstance(appCtx)
    val cycle = prefs.notificationCycleIndex
    val categories = listOf("trending", "english", "punjabi", "odia", "hindi90s", "trending")
    val category = categories[Math.floorMod(cycle, categories.size)]
    val followedArtists = prefs.loadFollowedArtists()
    val savedArtistTracks = prefs.loadSavedArtistTracks()
    val cached = prefs.loadCachedCatalog()
    val seed = ((cycle + 1L) * 13L + ((now / 1000L) % 79L)).coerceAtLeast(1L)

    val liveTracks = withTimeoutOrNull(4_500L) {
      runCatching {
        api.searchUnlimitedCatalog(
          query = "",
          category = category,
          limit = 18,
          seed = seed,
          nocache = true,
        )
      }.getOrDefault(emptyList())
    }.orEmpty()

    val followedLive = if (followedArtists.isNotEmpty() && (cycle % 2 == 0 || liveTracks.isEmpty())) {
      val artistQuery = followedArtists.elementAt(Math.floorMod(cycle, followedArtists.size))
      withTimeoutOrNull(2_800L) {
        runCatching {
          api.searchUnlimitedCatalog(
            query = artistQuery,
            limit = 8,
            nocache = true,
          )
        }.getOrDefault(emptyList())
      }.orEmpty()
    } else emptyList()

    val pool = (followedLive + liveTracks + savedArtistTracks + cached).distinctBy { it.songKey }
    val copy = NotificationContentPlanner.buildFreshPeriodicMessage(
      cycleIndex = cycle,
      catalog = pool,
      followedArtists = followedArtists,
      recentSongKeys = prefs.recentNotifiedSongKeys,
      lastArtistName = prefs.lastNotifiedArtistName,
    )

    val resolvedArt = api.resolveUrl(copy.artworkUrl).takeIf { it.isNotBlank() }
    val artworkBitmap = if (resolvedArt != null) {
      withTimeoutOrNull(2_500L) { fetchNotificationArtworkBitmap(appCtx, resolvedArt) }
    } else null

    val posted = showDiscoveryOrMoodNotification(
      ctx = appCtx,
      copy = copy,
      artwork = artworkBitmap,
      slotOffset = cycle,
    )
    if (posted) {
      prefs.notificationCycleIndex = (cycle + 1) % 12
      if (!force) prefs.lastTrendingNotifAtMs = now
      if (copy.songKey.isNotBlank()) {
        prefs.recentNotifiedSongKeys = prefs.recentNotifiedSongKeys + copy.songKey
      }
      if (copy.artistName.isNotBlank()) {
        prefs.lastNotifiedArtistName = copy.artistName
      }
    }
    return posted
  }

  private suspend fun fetchNotificationArtworkBitmap(ctx: Context, url: String): Bitmap? =
    withContext(Dispatchers.IO) {
      runCatching {
        val req = Request.Builder().url(url).get().build()
        RhythmXApi.sharedArtworkOkHttpClient(ctx).newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@use null
          val bytes = resp.body?.bytes() ?: return@use null
          if (bytes.isEmpty() || bytes.size > 2_000_000) return@use null
          val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
          BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        }
      }.getOrNull()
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
        RhythmNotifications.schedulePeriodicWork(appCtx, forceReschedule = true)
      }
    }
  }
}

/**
 * Unexported internal alarm receiver ensuring external packages cannot forge periodic alarm triggers.
 */
class RhythmAlarmReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    val prefs = PreferencesStore(appCtx)
    if (!prefs.appUpdateNotificationsEnabled && !prefs.trendingMoodNotificationsEnabled) return
    if (intent?.action != RhythmNotifications.ACTION_PERIODIC_ALARM) return

    prefs.nextNotificationAlarmAtMs = 0L
    RhythmNotifications.armNextAlarmIfNeeded(appCtx, forceReschedule = true)
    val pm = appCtx.getSystemService(PowerManager::class.java)
    val wakeLock = runCatching {
      pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RhythmX:NotifAlarmWakeLock")?.apply {
        acquire(10_000L)
      }
    }.getOrNull()
    val pendingResult = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        withTimeoutOrNull(9_000L) {
          RhythmNotifications.executeCheckAndDispatch(appCtx)
        }
      } finally {
        runCatching {
          if (wakeLock?.isHeld == true) wakeLock.release()
        }
        pendingResult.finish()
      }
    }
  }
}

class RhythmNotificationWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    return runCatching {
      RhythmNotifications.executeCheckAndDispatch(applicationContext)
      Result.success()
    }.getOrElse {
      if (runAttemptCount < 2) Result.retry() else Result.failure()
    }
  }
}
