package com.highfest.music.widget

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.os.Build
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorInt
import androidx.annotation.IdRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.highfest.music.MainActivity
import com.highfest.music.R
import com.highfest.music.data.AlbumArtLoader
import com.highfest.music.data.LibraryPreferencesRepository
import com.highfest.music.data.LocalMusicScanner
import com.highfest.music.data.Track
import com.highfest.music.playback.RepeatModeOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object HighFestWidgetUpdater {
  private const val DEBOUNCE_MS = 60L
  private const val ARTWORK_SIZE_PX = 128
  private const val DIAL_SIZE_PX = 200
  private const val COMPACT_BG_WIDTH_PX = 400
  private const val COMPACT_BG_HEIGHT_PX = 100
  private const val EXPANDED_BG_WIDTH_PX = 420
  private const val EXPANDED_BG_HEIGHT_PX = 200

  private const val REQ_OPEN_ROOT = 100
  private const val REQ_OPEN_TRACK_INFO = 101
  private const val REQ_OPEN_DIAL = 102
  private const val REQ_PLAY_PAUSE = 201
  private const val REQ_NEXT = 202
  private const val REQ_PREV = 203
  private const val REQ_FAVORITE = 204
  private const val REQ_SHUFFLE = 205
  private const val REQ_REPEAT = 206
  private const val REQ_ROTATE_BACK = 207
  private const val REQ_ROTATE_FWD = 208

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val refreshChannel = Channel<Context>(Channel.CONFLATED)

  init {
    scope.launch {
      for (firstContext in refreshChannel) {
        var latestContext = firstContext
        delay(DEBOUNCE_MS)
        while (true) {
          val next = refreshChannel.tryReceive().getOrNull() ?: break
          latestContext = next
        }
        runCatching {
          updateAllWidgets(latestContext)
        }
      }
    }
  }

  fun hasActiveWidgets(context: Context): Boolean {
    val appContext = context.applicationContext ?: context
    val manager = AppWidgetManager.getInstance(appContext)
    val componentName = ComponentName(appContext, HighFestWidgetProvider::class.java)
    return manager.getAppWidgetIds(componentName).isNotEmpty()
  }

  fun requestUpdate(context: Context) {
    val appContext = context.applicationContext ?: context
    refreshChannel.trySend(appContext)
  }

  suspend fun updateAllWidgets(context: Context) {
    val appContext = context.applicationContext ?: context
    val appWidgetManager = AppWidgetManager.getInstance(appContext)
    val componentName = ComponentName(appContext, HighFestWidgetProvider::class.java)
    val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
    if (appWidgetIds.isEmpty()) return

    val snapshot = buildSnapshot(appContext)
    val rawArtwork = snapshot.track?.let { track ->
      AlbumArtLoader.loadAlbumArt(appContext, track, ARTWORK_SIZE_PX)
    }
    val seed = snapshot.track?.id ?: 0L
    val artworkBitmap = WidgetThemeRenderer.renderArtworkBitmap(
      source = rawArtwork,
      seed = seed,
      config = snapshot.designConfig,
      sizePx = ARTWORK_SIZE_PX,
      circular = true
    )
    val rotationPhaseDeg = ((snapshot.positionMs / 1000f) * 18f) % 360f
    val dialBitmap = WidgetThemeRenderer.renderSolarRotaryDial(
      config = snapshot.designConfig,
      progressFraction = snapshot.progressFraction,
      isPlaying = snapshot.isPlaying,
      sizePx = DIAL_SIZE_PX,
      rotationPhaseDeg = rotationPhaseDeg
    )
    val compactBg = WidgetThemeRenderer.renderCardBackground(
      config = snapshot.designConfig,
      widthPx = COMPACT_BG_WIDTH_PX,
      heightPx = COMPACT_BG_HEIGHT_PX,
      isPlaying = snapshot.isPlaying
    )
    val expandedBg = WidgetThemeRenderer.renderCardBackground(
      config = snapshot.designConfig,
      widthPx = EXPANDED_BG_WIDTH_PX,
      heightPx = EXPANDED_BG_HEIGHT_PX,
      isPlaying = snapshot.isPlaying
    )

    val compactViews = buildRemoteViews(
      context = appContext,
      layoutResId = R.layout.widget_highfest_compact,
      snapshot = snapshot,
      bgBitmap = compactBg,
      dialBitmap = dialBitmap,
      artworkBitmap = artworkBitmap,
      isExpanded = false
    )
    val expandedViews = buildRemoteViews(
      context = appContext,
      layoutResId = R.layout.widget_highfest_expanded,
      snapshot = snapshot,
      bgBitmap = expandedBg,
      dialBitmap = dialBitmap,
      artworkBitmap = artworkBitmap,
      isExpanded = true
    )

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val responsiveViews = RemoteViews(
        mapOf(
          SizeF(180f, 52f) to compactViews,
          SizeF(250f, 110f) to expandedViews
        )
      )
      appWidgetIds.forEach { appWidgetId ->
        appWidgetManager.updateAppWidget(appWidgetId, responsiveViews)
      }
    } else {
      appWidgetIds.forEach { appWidgetId ->
        val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
        val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
        val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 56)
        val tier = WidgetSizeResolver.resolveTier(minWidth, minHeight)
        val views = when (tier) {
          WidgetSizeTier.COMPACT_4X1 -> compactViews
          WidgetSizeTier.EXPANDED_4X2 -> expandedViews
        }
        appWidgetManager.updateAppWidget(appWidgetId, views)
      }
    }
  }

  private suspend fun buildSnapshot(context: Context): HighFestWidgetSnapshot {
    val prefsRepo = LibraryPreferencesRepository(context)
    val designConfig = prefsRepo.getCurrentDesignConfig()
    val favoriteIds = prefsRepo.getCurrentFavorites()
    val recentIds = prefsRepo.getCurrentRecentTrackIds()
    val hasPermission = hasAudioReadPermission(context)

    val track: Track?
    val isPlaying: Boolean
    val positionMs: Long
    val durationMs: Long
    val shuffleEnabled: Boolean
    val repeatMode: RepeatModeOption
    val queueSize: Int

    if (LivePlaybackBridge.hasActiveSession) {
      track = LivePlaybackBridge.currentTrack
      isPlaying = LivePlaybackBridge.isPlaying
      positionMs = LivePlaybackBridge.positionMs
      durationMs = LivePlaybackBridge.durationMs
      shuffleEnabled = LivePlaybackBridge.shuffleEnabled
      repeatMode = LivePlaybackBridge.repeatMode
      queueSize = LivePlaybackBridge.queueSize
    } else if (hasPermission) {
      val scanned = LocalMusicScanner(context).scanLocalAudio()
      val byId = scanned.associateBy { it.id }
      track = recentIds.firstNotNullOfOrNull { byId[it] } ?: scanned.firstOrNull()
      isPlaying = false
      positionMs = 0L
      durationMs = track?.durationMs ?: 0L
      shuffleEnabled = false
      repeatMode = RepeatModeOption.OFF
      queueSize = scanned.size
    } else {
      track = null
      isPlaying = false
      positionMs = 0L
      durationMs = 0L
      shuffleEnabled = false
      repeatMode = RepeatModeOption.OFF
      queueSize = 0
    }

    val isFavorite = track != null && track.id in favoriteIds
    return HighFestWidgetSnapshot(
      track = track,
      isPlaying = isPlaying,
      isFavorite = isFavorite,
      shuffleEnabled = shuffleEnabled,
      repeatMode = repeatMode,
      positionMs = positionMs,
      durationMs = durationMs,
      queueSize = queueSize,
      hasPermission = hasPermission,
      designConfig = designConfig
    )
  }

  private fun buildRemoteViews(
    context: Context,
    layoutResId: Int,
    snapshot: HighFestWidgetSnapshot,
    bgBitmap: Bitmap,
    dialBitmap: Bitmap,
    artworkBitmap: Bitmap,
    isExpanded: Boolean
  ): RemoteViews {
    val views = RemoteViews(context.packageName, layoutResId)
    val config = snapshot.designConfig
    val bgColor = WidgetThemeRenderer.hexToColorInt(config.backgroundHex)
    val primaryColor = WidgetThemeRenderer.hexToColorInt(config.primaryAccentHex)
    val secondaryColor = WidgetThemeRenderer.hexToColorInt(config.secondaryAccentHex)
    val textPrimaryColor = WidgetThemeRenderer.hexToColorInt(config.textPrimaryHex)
    val textSecondaryColor = WidgetThemeRenderer.hexToColorInt(config.textSecondaryHex)

    views.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)
    views.setImageViewBitmap(R.id.widget_solar_dial_bg, dialBitmap)
    views.setImageViewBitmap(R.id.widget_album_art, artworkBitmap)

    views.setViewVisibility(
      R.id.widget_solar_spinner,
      if (snapshot.isPlaying) View.VISIBLE else View.GONE
    )
    views.setViewVisibility(
      R.id.widget_solar_paused_ring,
      if (snapshot.isPlaying) View.GONE else View.VISIBLE
    )
    tintIcon(views, R.id.widget_solar_paused_ring, primaryColor)

    views.setTextViewText(R.id.widget_track_title, snapshot.titleText)
    views.setTextColor(R.id.widget_track_title, textPrimaryColor)
    views.setTextViewText(R.id.widget_track_artist, snapshot.subtitleText)
    views.setTextColor(R.id.widget_track_artist, textSecondaryColor)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      views.setColorStateList(
        R.id.widget_solar_spinner,
        "setIndeterminateTintList",
        ColorStateList.valueOf(primaryColor)
      )
      views.setColorStateList(
        R.id.widget_btn_play_pause,
        "setBackgroundTintList",
        ColorStateList.valueOf(primaryColor)
      )
    }

    val playPauseIcon = if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
    views.setImageViewResource(R.id.widget_btn_play_pause, playPauseIcon)
    val pillColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) primaryColor else 0xFF00F0FF.toInt()
    val playIconTint = if (ColorUtils.calculateLuminance(pillColor) > 0.4) {
      if (ColorUtils.calculateLuminance(bgColor) < 0.35) bgColor else 0xFF07090F.toInt()
    } else {
      textPrimaryColor
    }
    tintIcon(views, R.id.widget_btn_play_pause, playIconTint)

    tintIcon(views, R.id.widget_btn_prev, textPrimaryColor)
    tintIcon(views, R.id.widget_btn_next, textPrimaryColor)
    tintIcon(views, R.id.widget_btn_rotate_back, primaryColor)
    tintIcon(views, R.id.widget_btn_rotate_fwd, primaryColor)

    val hasActiveTrack = snapshot.track != null
    views.setOnClickPendingIntent(
      R.id.widget_root,
      createOpenMainPendingIntent(context, REQ_OPEN_ROOT, openNowPlaying = hasActiveTrack)
    )
    views.setOnClickPendingIntent(
      R.id.widget_track_info,
      createOpenMainPendingIntent(context, REQ_OPEN_TRACK_INFO, openNowPlaying = hasActiveTrack)
    )
    views.setOnClickPendingIntent(
      R.id.widget_solar_dial_touch,
      createOpenSolarDialPendingIntent(context, REQ_OPEN_DIAL)
    )
    views.setOnClickPendingIntent(
      R.id.widget_btn_rotate_back,
      createActionPendingIntent(context, HighFestWidgetProvider.ACTION_ROTATE_SEEK_BACKWARD, REQ_ROTATE_BACK)
    )
    views.setOnClickPendingIntent(
      R.id.widget_btn_rotate_fwd,
      createActionPendingIntent(context, HighFestWidgetProvider.ACTION_ROTATE_SEEK_FORWARD, REQ_ROTATE_FWD)
    )
    views.setOnClickPendingIntent(
      R.id.widget_btn_play_pause,
      createActionPendingIntent(context, HighFestWidgetProvider.ACTION_PLAY_PAUSE, REQ_PLAY_PAUSE)
    )
    views.setOnClickPendingIntent(
      R.id.widget_btn_next,
      createActionPendingIntent(context, HighFestWidgetProvider.ACTION_NEXT, REQ_NEXT)
    )
    views.setOnClickPendingIntent(
      R.id.widget_btn_prev,
      createActionPendingIntent(context, HighFestWidgetProvider.ACTION_PREV, REQ_PREV)
    )

    if (isExpanded) {
      views.setTextViewText(R.id.widget_preset_badge, snapshot.badgeText)
      views.setTextColor(R.id.widget_preset_badge, primaryColor)
      views.setTextViewText(R.id.widget_time_elapsed, snapshot.currentTimeText)
      views.setTextColor(R.id.widget_time_elapsed, primaryColor)
      views.setTextViewText(R.id.widget_time_total, snapshot.totalTimeText)
      views.setTextColor(R.id.widget_time_total, textSecondaryColor)

      val favIcon = if (snapshot.isFavorite) {
        R.drawable.ic_widget_heart_filled
      } else {
        R.drawable.ic_widget_heart_outline
      }
      views.setImageViewResource(R.id.widget_btn_favorite, favIcon)
      tintIcon(views, R.id.widget_btn_favorite, if (snapshot.isFavorite) secondaryColor else textSecondaryColor)

      tintIcon(
        views,
        R.id.widget_btn_shuffle,
        if (snapshot.shuffleEnabled) primaryColor else textSecondaryColor
      )

      val repeatIcon = if (snapshot.repeatMode == RepeatModeOption.ONE) {
        R.drawable.ic_widget_repeat_one
      } else {
        R.drawable.ic_widget_repeat
      }
      views.setImageViewResource(R.id.widget_btn_repeat, repeatIcon)
      tintIcon(
        views,
        R.id.widget_btn_repeat,
        if (snapshot.repeatMode == RepeatModeOption.OFF) textSecondaryColor else primaryColor
      )

      views.setOnClickPendingIntent(
        R.id.widget_btn_favorite,
        createActionPendingIntent(context, HighFestWidgetProvider.ACTION_TOGGLE_FAVORITE, REQ_FAVORITE)
      )
      views.setOnClickPendingIntent(
        R.id.widget_btn_shuffle,
        createActionPendingIntent(context, HighFestWidgetProvider.ACTION_TOGGLE_SHUFFLE, REQ_SHUFFLE)
      )
      views.setOnClickPendingIntent(
        R.id.widget_btn_repeat,
        createActionPendingIntent(context, HighFestWidgetProvider.ACTION_CYCLE_REPEAT, REQ_REPEAT)
      )
    }

    return views
  }

  private fun tintIcon(views: RemoteViews, @IdRes viewId: Int, @ColorInt colorInt: Int) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      views.setColorStateList(viewId, "setImageTintList", ColorStateList.valueOf(colorInt))
    } else {
      views.setInt(viewId, "setColorFilter", colorInt)
    }
  }

  private fun createOpenMainPendingIntent(
    context: Context,
    requestCode: Int,
    openNowPlaying: Boolean
  ): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
      if (openNowPlaying) {
        putExtra(MainActivity.EXTRA_OPEN_NOW_PLAYING, true)
      }
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or
        Intent.FLAG_ACTIVITY_SINGLE_TOP or
        Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return PendingIntent.getActivity(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
  }

  private fun createOpenSolarDialPendingIntent(context: Context, requestCode: Int): PendingIntent {
    val intent = Intent(context, SolarRotaryDialActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return PendingIntent.getActivity(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
  }

  private fun createActionPendingIntent(
    context: Context,
    action: String,
    requestCode: Int
  ): PendingIntent {
    val intent = Intent(context, HighFestWidgetProvider::class.java).apply {
      this.action = action
    }
    return PendingIntent.getBroadcast(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
  }

  internal fun hasAudioReadPermission(context: Context): Boolean {
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      Manifest.permission.READ_MEDIA_AUDIO
    } else {
      Manifest.permission.READ_EXTERNAL_STORAGE
    }
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
  }
}
