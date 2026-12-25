package com.example

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.AndroidConnectivityObserver
import com.example.data.remote.NetworkModule
import com.example.ui.screens.OfflineGateScreen
import com.example.ui.theme.MalaebTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("ملاعب", appName)
  }

  @Test
  fun `offline gate screen renders and handles retry click`() {
    var retried = false
    composeTestRule.setContent {
      MalaebTheme {
        OfflineGateScreen(
          isChecking = false,
          onRetry = { retried = true },
        )
      }
    }

    composeTestRule.onNodeWithTag("offline_gate_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("offline_retry_button").performClick()
    assertTrue(retried)
  }

  @Test
  fun `AndroidConnectivityObserver rejects unvalidated captive portal and accepts validated network`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val activeNetwork = cm.activeNetwork
    val capabilities = ShadowNetworkCapabilities.newInstance()
    val shadowCap = Shadows.shadowOf(capabilities)
    shadowCap.addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    shadowCap.addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)
    Shadows.shadowOf(cm).setNetworkCapabilities(activeNetwork, capabilities)

    val observer = AndroidConnectivityObserver(context)
    assertFalse("Captive portal without NET_CAPABILITY_VALIDATED must report offline", observer.isOnline())

    shadowCap.addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    assertTrue("Validated network with INTERNET and NOT_SUSPENDED must report online", observer.isOnline())
  }

  @Test
  fun `NetworkModule resetDiskCacheOnStartup preserves valid HTTP and image caches while cleaning stale temps`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val httpCacheDir = File(context.cacheDir, "malaeb_http_cache").apply { mkdirs() }
    val imageCacheDir = File(context.cacheDir, "malaeb_image_cache").apply { mkdirs() }
    val staleDir = File(context.cacheDir, "malaeb_http_cache_stale_12345").apply { mkdirs() }
    val httpJournal = File(httpCacheDir, "journal.tmp").apply { writeText("valid-http-cache") }
    val imageEntry = File(imageCacheDir, "logo.tmp").apply { writeText("valid-image-cache") }
    File(staleDir, "leftover.tmp").writeText("stale")

    NetworkModule.resetDiskCacheOnStartup(context)
    val deadline = System.currentTimeMillis() + 1_000L
    while (staleDir.exists() && System.currentTimeMillis() < deadline) {
      Thread.sleep(15L)
    }

    assertTrue("Valid HTTP cache must be preserved across startup", httpJournal.exists())
    assertTrue("Valid image cache must be preserved across startup", imageEntry.exists())
    assertFalse("Leftover *_stale_* temp directory must be removed", staleDir.exists())
  }
}
