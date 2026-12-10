package com.highfest.music

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.highfest.music.ui.HighFestRoute
import com.highfest.music.ui.HighFestViewModel

class MainActivity : ComponentActivity() {

  companion object {
    const val EXTRA_OPEN_NOW_PLAYING = "open_now_playing"
  }

  private val viewModel: HighFestViewModel by viewModels()
  private var openNowPlayingTrigger by mutableIntStateOf(0)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    consumeWidgetIntent(intent)

    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
    )

    setContent {
      val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
      ) {
        viewModel.onPermissionResult()
      }

      val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
      ) { uri ->
        if (uri != null) {
          runCatching {
            contentResolver.takePersistableUriPermission(
              uri,
              Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
          }
          viewModel.onAudioFilePicked(uri)
        }
      }

      val requestPermissionsAction = {
        val perms = buildList {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.READ_MEDIA_AUDIO)
            add(Manifest.permission.POST_NOTIFICATIONS)
          } else {
            add(Manifest.permission.READ_EXTERNAL_STORAGE)
          }
        }.toTypedArray()
        permissionLauncher.launch(perms)
      }

      val pickAudioAction = {
        audioPickerLauncher.launch(arrayOf("audio/*"))
      }

      HighFestRoute(
        viewModel = viewModel,
        onRequestStoragePermission = requestPermissionsAction,
        onPickAudioFile = pickAudioAction,
        openNowPlayingRequestKey = openNowPlayingTrigger
      )
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    consumeWidgetIntent(intent)
  }

  private fun consumeWidgetIntent(intent: Intent?) {
    if (intent?.getBooleanExtra(EXTRA_OPEN_NOW_PLAYING, false) == true) {
      intent.removeExtra(EXTRA_OPEN_NOW_PLAYING)
      openNowPlayingTrigger++
    }
  }
}
