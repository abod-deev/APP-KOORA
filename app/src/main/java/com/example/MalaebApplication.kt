package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.NetworkModule
import com.example.data.repository.FootballRepository
import com.example.ui.components.MalaebImageLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MalaebApplication : Application(), ImageLoaderFactory {

  private val startupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  val footballRepository: FootballRepository by lazy {
    NetworkModule.initialize(this)
    FootballRepository(enableLaunchCacheWarming = true)
  }

  val preferencesRepository: UserPreferencesRepository by lazy {
    UserPreferencesRepository(this)
  }

  override fun onCreate() {
    super.onCreate()
    NetworkModule.resetDiskCacheOnStartup(this)
    val appContext = applicationContext
    startupScope.launch {
      NetworkModule.warmUp()
      MalaebImageLoader.get(appContext)
    }
  }

  fun clearAllSessionCaches() {
    footballRepository.clearSessionCache()
    NetworkModule.clearCache()
    MalaebImageLoader.clearCaches(this)
  }

  override fun newImageLoader(): ImageLoader {
    return MalaebImageLoader.get(this)
  }
}
