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
import android.widget.Toast
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
  companion object {
    val isInPipMode = mutableStateOf(false)
    val canAutoEnterPip = mutableStateOf(false)
    val pendingDeepLink = mutableStateOf<com.example.novastreammobile.ui.main.AppScreen.Detail?>(null)
    val openUpdateCheckRequested = mutableStateOf(false)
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
    if (intent?.getBooleanExtra("open_update_check", false) == true) {
      openUpdateCheckRequested.value = true
    }
    val data = intent?.data
    android.util.Log.d("MainActivity", "handleIntent: data=$data, extras=${intent?.extras}")

    if (data?.scheme == "novastream" && data.host == "auth") {
      val path = data.path.orEmpty()
      if (path.contains("anilist")) {
        val fragment = data.fragment.orEmpty()
        val tokenMatch = Regex("""access_token=([^&]+)""").find(fragment)
        val token = tokenMatch?.groupValues?.get(1) ?: data.getQueryParameter("access_token")
        if (!token.isNullOrBlank()) {
          CoroutineScope(Dispatchers.IO).launch {
            val res = com.example.novastreammobile.data.sync.TrackerSyncManager.verifyAndSaveAniListToken(applicationContext, token)
            withContext(Dispatchers.Main) {
              res.onSuccess { user ->
                Toast.makeText(this@MainActivity, "AniList connected: $user", Toast.LENGTH_SHORT).show()
              }.onFailure { err ->
                Toast.makeText(this@MainActivity, "AniList auth failed: ${err.message}", Toast.LENGTH_LONG).show()
              }
            }
          }
        }
        return
      }
      if (path.contains("mal")) {
        val code = data.getQueryParameter("code")
        if (!code.isNullOrBlank()) {
          CoroutineScope(Dispatchers.IO).launch {
            val res = com.example.novastreammobile.data.sync.TrackerSyncManager.exchangeMalAuthCode(applicationContext, code)
            withContext(Dispatchers.Main) {
              res.onSuccess { user ->
                Toast.makeText(this@MainActivity, "MyAnimeList connected: $user", Toast.LENGTH_SHORT).show()
              }.onFailure { err ->
                Toast.makeText(this@MainActivity, "MAL auth failed: ${err.message}", Toast.LENGTH_LONG).show()
              }
            }
          }
        }
        return
      }
    }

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

  override fun onStart() {
    super.onStart()
    com.example.novastreammobile.data.sync.FirebasePresenceManager.onForeground(applicationContext)
  }

  override fun onStop() {
    super.onStop()
    com.example.novastreammobile.data.sync.FirebasePresenceManager.onBackground()
    com.example.novastreammobile.data.backup.DriveBackupManager.triggerAutoBackupOnBackgroundIfNeeded(applicationContext)
  }

  override fun onPictureInPictureModeChanged(
    isInPictureInPictureMode: Boolean,
    newConfig: Configuration
  ) {
    super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    isInPipMode.value = isInPictureInPictureMode
  }
}
