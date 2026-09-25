package com.example.novastreammobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.novastreammobile.theme.NovaStreamMobileTheme

import android.content.res.Configuration
import androidx.compose.runtime.mutableStateOf

class MainActivity : ComponentActivity() {
  companion object {
    val isInPipMode = mutableStateOf(false)
    val canAutoEnterPip = mutableStateOf(false)
    val pendingDeepLink = mutableStateOf<com.example.novastreammobile.ui.main.AppScreen.Detail?>(null)
  }

  override fun onUserLeaveHint() {
    super.onUserLeaveHint()
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && canAutoEnterPip.value) {
      try {
        val params = android.app.PictureInPictureParams.Builder()
          .setAspectRatio(android.util.Rational(16, 9))
          .build()
        enterPictureInPictureMode(params)
      } catch (_: Exception) {}
    }
  }

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIntent(intent)
  }

  private fun handleIntent(intent: android.content.Intent?) {
    val data = intent?.data
    android.util.Log.d("MainActivity", "handleIntent: data=$data, extras=${intent?.extras}")
    val animeId = when {
      data?.scheme == "novastream" && (data.host == "anime" || data.authority == "anime") -> data.lastPathSegment
      intent?.hasExtra("animeId") == true -> intent.getStringExtra("animeId")
      else -> null
    }
    android.util.Log.d("MainActivity", "handleIntent: resolved animeId=$animeId")

    if (!animeId.isNullOrBlank()) {
      val title = intent?.getStringExtra("animeTitle") ?: "Anime"
      val poster = intent?.getStringExtra("posterUrl") ?: ""
      pendingDeepLink.value = com.example.novastreammobile.ui.main.AppScreen.Detail(animeId, title, poster)
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    installSplashScreen()
    super.onCreate(savedInstanceState)

    // Request Notification permission on Android 13+
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
      if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
        requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
      }
    }

    handleIntent(intent)

    enableEdgeToEdge()
    setContent {
      NovaStreamMobileTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          com.example.novastreammobile.ui.main.MainScreen()
        }
      }
    }
  }

  override fun onPictureInPictureModeChanged(
    isInPictureInPictureMode: Boolean,
    newConfig: Configuration
  ) {
    super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    isInPipMode.value = isInPictureInPictureMode
  }
}
