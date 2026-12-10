package com.highfest.music.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HighFestWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray
  ) {
    super.onUpdate(context, appWidgetManager, appWidgetIds)
    HighFestWidgetUpdater.requestUpdate(context)
  }

  override fun onAppWidgetOptionsChanged(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    newOptions: Bundle
  ) {
    super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    HighFestWidgetUpdater.requestUpdate(context)
  }

  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action
    if (action != null && action in WIDGET_ACTIONS) {
      val pendingResult = goAsync()
      val appContext = context.applicationContext ?: context
      actionScope.launch {
        try {
          HighFestWidgetActionHandler.handleAction(appContext, action)
        } finally {
          pendingResult.finish()
        }
      }
      return
    }
    super.onReceive(context, intent)
  }

  companion object {
    const val ACTION_PLAY_PAUSE = "com.highfest.music.widget.ACTION_PLAY_PAUSE"
    const val ACTION_NEXT = "com.highfest.music.widget.ACTION_NEXT"
    const val ACTION_PREV = "com.highfest.music.widget.ACTION_PREV"
    const val ACTION_ROTATE_SEEK_FORWARD = "com.highfest.music.widget.ACTION_ROTATE_SEEK_FORWARD"
    const val ACTION_ROTATE_SEEK_BACKWARD = "com.highfest.music.widget.ACTION_ROTATE_SEEK_BACKWARD"
    const val ACTION_TOGGLE_FAVORITE = "com.highfest.music.widget.ACTION_TOGGLE_FAVORITE"
    const val ACTION_TOGGLE_SHUFFLE = "com.highfest.music.widget.ACTION_TOGGLE_SHUFFLE"
    const val ACTION_CYCLE_REPEAT = "com.highfest.music.widget.ACTION_CYCLE_REPEAT"

    private val WIDGET_ACTIONS = setOf(
      ACTION_PLAY_PAUSE,
      ACTION_NEXT,
      ACTION_PREV,
      ACTION_ROTATE_SEEK_FORWARD,
      ACTION_ROTATE_SEEK_BACKWARD,
      ACTION_TOGGLE_FAVORITE,
      ACTION_TOGGLE_SHUFFLE,
      ACTION_CYCLE_REPEAT
    )

    private val actionScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  }
}
