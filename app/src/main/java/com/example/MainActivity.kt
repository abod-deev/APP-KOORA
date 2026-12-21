package com.example

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.AndroidConnectivityObserver
import com.example.data.remote.NetworkModule
import com.example.data.repository.FootballRepository
import com.example.ui.MalaebApp
import com.example.ui.components.MalaebImageLoader
import java.util.Locale

class MainActivity : ComponentActivity() {
  private val repository by lazy {
    NetworkModule.initialize(applicationContext)
    (application as? MalaebApplication)?.footballRepository
      ?: FootballRepository(enableLaunchCacheWarming = true)
  }
  private val preferencesRepository by lazy {
    (application as? MalaebApplication)?.preferencesRepository
      ?: UserPreferencesRepository(applicationContext)
  }
  private val connectivityObserver by lazy {
    AndroidConnectivityObserver(applicationContext)
  }

  override fun attachBaseContext(newBase: Context) {
    val arabicLocale = Locale.forLanguageTag("ar")
    Locale.setDefault(arabicLocale)
    val config = Configuration(newBase.resources.configuration).apply {
      setLocale(arabicLocale)
      setLayoutDirection(arabicLocale)
    }
    super.attachBaseContext(newBase.createConfigurationContext(config))
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      MalaebApp(
        repository = repository,
        preferencesRepository = preferencesRepository,
        connectivityObserver = connectivityObserver,
      )
    }
  }

  override fun onDestroy() {
    if (isFinishing && !isChangingConfigurations) {
      (application as? MalaebApplication)?.clearAllSessionCaches() ?: run {
        repository.clearSessionCache()
        NetworkModule.clearCache()
        MalaebImageLoader.clearCaches(applicationContext)
      }
    }
    super.onDestroy()
  }
}
