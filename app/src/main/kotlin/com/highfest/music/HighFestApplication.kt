package com.highfest.music

import android.app.Application
import com.highfest.music.data.LibraryPreferencesRepository
import com.highfest.music.widget.HighFestWidgetUpdater

class HighFestApplication : Application() {
  override fun onCreate() {
    super.onCreate()
    LibraryPreferencesRepository.onWidgetSyncRequested = { ctx ->
      HighFestWidgetUpdater.requestUpdate(ctx)
    }
  }
}
