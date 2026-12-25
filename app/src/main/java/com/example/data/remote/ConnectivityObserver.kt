package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

interface ConnectivityObserver {
  fun isOnline(): Boolean
  fun observeIsOnline(): Flow<Boolean>
}

class AndroidConnectivityObserver internal constructor(
  context: Context,
  private val retryDelaysMs: List<Long>,
  retryDispatcher: CoroutineDispatcher,
  private val registerCallbackAction: (ConnectivityManager, ConnectivityManager.NetworkCallback) -> Unit,
  private val unregisterCallbackAction: (ConnectivityManager, ConnectivityManager.NetworkCallback) -> Unit,
) : ConnectivityObserver {

  constructor(context: Context) : this(
    context = context,
    retryDelaysMs = DEFAULT_RETRY_DELAYS_MS,
    retryDispatcher = Dispatchers.Default,
    registerCallbackAction = { cm, cb -> cm.registerDefaultNetworkCallback(cb) },
    unregisterCallbackAction = { cm, cb -> cm.unregisterNetworkCallback(cb) },
  )

  private val connectivityManager: ConnectivityManager? =
    context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

  override fun isOnline(): Boolean {
    return runCatching {
      val cm = connectivityManager ?: return false
      val activeNetwork = cm.activeNetwork ?: return false
      hasUsableInternet(cm.getNetworkCapabilities(activeNetwork))
    }.getOrDefault(false)
  }

  private fun hasUsableInternet(capabilities: NetworkCapabilities?): Boolean {
    if (capabilities == null) return false
    val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    val notSuspended = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)
    } else {
      true
    }
    val validated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } else {
      true
    }
    return hasInternet && notSuspended && validated
  }

  private val callbackLock = Any()
  private val listeners = LinkedHashSet<(Boolean) -> Unit>()
  private var activeCallback: ConnectivityManager.NetworkCallback? = null
  private var isRegistering = false
  private var retryJob: Job? = null
  private var retryGeneration = 0L
  private val retryScope = CoroutineScope(SupervisorJob() + retryDispatcher)

  override fun observeIsOnline(): Flow<Boolean> = callbackFlow {
    val listener: (Boolean) -> Unit = { online -> trySend(online) }
    trySend(isOnline())
    val cm = connectivityManager
    if (cm == null) {
      close()
      return@callbackFlow
    }

    registerListener(cm, listener)
    awaitClose {
      unregisterListener(cm, listener)
    }
  }.distinctUntilChanged()

  private fun createCallback(cm: ConnectivityManager): ConnectivityManager.NetworkCallback {
    return object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        dispatch(isOnline())
      }

      override fun onLost(network: Network) {
        val active = runCatching { cm.activeNetwork }.getOrNull()
        if (active == null || active == network) {
          dispatch(false)
        } else {
          dispatch(isOnline())
        }
      }

      override fun onUnavailable() {
        dispatch(false)
      }

      override fun onCapabilitiesChanged(
        network: Network,
        networkCapabilities: NetworkCapabilities,
      ) {
        val active = runCatching { cm.activeNetwork }.getOrNull()
        if (active == null || active == network) {
          dispatch(hasUsableInternet(networkCapabilities))
        } else {
          dispatch(isOnline())
        }
      }
    }
  }

  private fun registerListener(cm: ConnectivityManager, listener: (Boolean) -> Unit) {
    val shouldAttemptNow = synchronized(callbackLock) {
      listeners.add(listener)
      activeCallback == null && !isRegistering && retryJob == null
    }
    if (shouldAttemptNow) {
      attemptRegistration(cm, activeRetryToken = null)
    }
  }

  private fun attemptRegistration(cm: ConnectivityManager, activeRetryToken: Long?): Boolean {
    val callbackToRegister = synchronized(callbackLock) {
      if (listeners.isEmpty() || activeCallback != null || isRegistering) {
        return activeCallback != null
      }
      isRegistering = true
      createCallback(cm)
    }

    val registered = runCatching {
      registerCallbackAction(cm, callbackToRegister)
      true
    }.getOrDefault(false)

    var shouldUnregisterNow = false
    var shouldScheduleRetry = false
    var nextRetryToken = 0L
    var jobToCancel: Job? = null

    synchronized(callbackLock) {
      isRegistering = false
      if (registered) {
        if (listeners.isEmpty()) {
          shouldUnregisterNow = true
        } else {
          activeCallback = callbackToRegister
          if (activeRetryToken == null || retryGeneration != activeRetryToken) {
            jobToCancel = retryJob
          }
          retryJob = null
          retryGeneration++
        }
      } else {
        val currentLoopStillActive = activeRetryToken != null && retryGeneration == activeRetryToken
        if (listeners.isNotEmpty() && activeCallback == null && !currentLoopStillActive && retryJob == null) {
          shouldScheduleRetry = true
          retryGeneration++
          nextRetryToken = retryGeneration
        }
      }
    }

    jobToCancel?.cancel()
    if (shouldUnregisterNow) {
      runCatching { unregisterCallbackAction(cm, callbackToRegister) }
      return false
    }
    if (registered) {
      dispatch(isOnline())
      return true
    }
    if (shouldScheduleRetry) {
      launchRetryLoop(cm, nextRetryToken)
    }
    return false
  }

  private fun launchRetryLoop(cm: ConnectivityManager, token: Long) {
    if (retryDelaysMs.isEmpty()) return
    val newJob = retryScope.launch(start = CoroutineStart.LAZY) {
      var attempt = 0
      try {
        while (isActive) {
          val delayMs = retryDelaysMs[attempt.coerceAtMost(retryDelaysMs.lastIndex)]
          attempt++
          delay(delayMs)
          val shouldContinue = synchronized(callbackLock) {
            retryGeneration == token && listeners.isNotEmpty() && activeCallback == null
          }
          if (!shouldContinue) break
          if (attemptRegistration(cm, activeRetryToken = token)) {
            break
          }
          val stillWanted = synchronized(callbackLock) {
            retryGeneration == token && listeners.isNotEmpty() && activeCallback == null
          }
          if (!stillWanted) break
        }
      } finally {
        synchronized(callbackLock) {
          if (retryGeneration == token && retryJob === coroutineContext[Job]) {
            retryJob = null
          }
        }
      }
    }
    val cancelImmediately = synchronized(callbackLock) {
      if (retryGeneration == token && listeners.isNotEmpty() && activeCallback == null && retryJob == null) {
        retryJob = newJob
        false
      } else {
        true
      }
    }
    if (cancelImmediately) {
      newJob.cancel()
    } else {
      newJob.start()
    }
  }

  private fun unregisterListener(cm: ConnectivityManager, listener: (Boolean) -> Unit) {
    val callbackToUnregister: ConnectivityManager.NetworkCallback?
    val jobToCancel: Job?
    synchronized(callbackLock) {
      listeners.remove(listener)
      if (listeners.isEmpty()) {
        retryGeneration++
        jobToCancel = retryJob
        retryJob = null
        callbackToUnregister = activeCallback
        activeCallback = null
      } else {
        jobToCancel = null
        callbackToUnregister = null
      }
    }
    jobToCancel?.cancel()
    if (callbackToUnregister != null) {
      runCatching { unregisterCallbackAction(cm, callbackToUnregister) }
    }
  }

  private fun dispatch(online: Boolean) {
    val snapshot = synchronized(callbackLock) { listeners.toList() }
    snapshot.forEach { it(online) }
  }

  companion object {
    private val DEFAULT_RETRY_DELAYS_MS = listOf(
      1_000L,
      2_000L,
      4_000L,
      8_000L,
      16_000L,
      30_000L,
    )
  }
}
