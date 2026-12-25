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
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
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

  @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
  @Test
  fun `AndroidConnectivityObserver shares single NetworkCallback across concurrent collectors and unregisters when idle`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val shadowCm = Shadows.shadowOf(cm)
    val activeNetwork = cm.activeNetwork
    val capabilities = ShadowNetworkCapabilities.newInstance()
    val shadowCap = Shadows.shadowOf(capabilities)
    shadowCap.addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    shadowCap.addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)
    shadowCap.addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    shadowCm.setNetworkCapabilities(activeNetwork, capabilities)

    val baselineCallbacks = shadowCm.networkCallbacks.toSet()
    val baseline = baselineCallbacks.size

    val observer = AndroidConnectivityObserver(context)
    assertEquals("No callback should be registered before subscription", baseline, shadowCm.networkCallbacks.size)

    val dispatcher = UnconfinedTestDispatcher(testScheduler)
    val events1 = mutableListOf<Boolean>()
    val events2 = mutableListOf<Boolean>()
    val events3 = mutableListOf<Boolean>()

    val job1 = launch(dispatcher) { observer.observeIsOnline().collect { events1 += it } }
    assertEquals("First collector registers exactly 1 NetworkCallback", baseline + 1, shadowCm.networkCallbacks.size)

    val job2 = launch(dispatcher) { observer.observeIsOnline().collect { events2 += it } }
    val job3 = launch(dispatcher) { observer.observeIsOnline().collect { events3 += it } }
    assertEquals("Concurrent collectors must share 1 NetworkCallback", baseline + 1, shadowCm.networkCallbacks.size)

    // Broadcast offline -> online through the single registered OS callback
    val sharedCallback = (shadowCm.networkCallbacks - baselineCallbacks).single()
    val offlineCaps = ShadowNetworkCapabilities.newInstance()
    sharedCallback.onCapabilitiesChanged(activeNetwork!!, offlineCaps)
    sharedCallback.onCapabilitiesChanged(activeNetwork, capabilities)
    assertEquals(listOf(true, false, true), events1)
    assertEquals(listOf(true, false, true), events2)
    assertEquals(listOf(true, false, true), events3)

    // Partial cancellation keeps the single callback alive
    job1.cancel()
    job2.cancel()
    assertEquals("Shared callback remains while one collector is active", baseline + 1, shadowCm.networkCallbacks.size)

    // Last cancellation unregisters immediately
    job3.cancel()
    assertEquals("Shared callback must unregister when subscriber count drops to 0", baseline, shadowCm.networkCallbacks.size)

    // Repeated open/close cycles must never accumulate callbacks
    repeat(5) {
      val sub = launch(dispatcher) { observer.observeIsOnline().collect {} }
      assertEquals(baseline + 1, shadowCm.networkCallbacks.size)
      sub.cancel()
      assertEquals(baseline, shadowCm.networkCallbacks.size)
    }
  }
}
