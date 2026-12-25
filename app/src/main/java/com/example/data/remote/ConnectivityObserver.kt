package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

interface ConnectivityObserver {
  fun isOnline(): Boolean
  fun observeIsOnline(): Flow<Boolean>
}

class AndroidConnectivityObserver(
  context: Context,
) : ConnectivityObserver {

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
    val callbackToRegister = synchronized(callbackLock) {
      listeners.add(listener)
      if (activeCallback == null && !isRegistering) {
        isRegistering = true
        createCallback(cm)
      } else {
        null
      }
    }
    if (callbackToRegister != null) {
      val registered = runCatching {
        cm.registerDefaultNetworkCallback(callbackToRegister)
        true
      }.getOrDefault(false)
      val shouldUnregisterNow = synchronized(callbackLock) {
        isRegistering = false
        if (!registered) {
          false
        } else if (listeners.isEmpty()) {
          true
        } else {
          activeCallback = callbackToRegister
          false
        }
      }
      if (shouldUnregisterNow) {
        runCatching { cm.unregisterNetworkCallback(callbackToRegister) }
      } else if (registered) {
        dispatch(isOnline())
      }
    }
  }

  private fun unregisterListener(cm: ConnectivityManager, listener: (Boolean) -> Unit) {
    val callbackToUnregister = synchronized(callbackLock) {
      listeners.remove(listener)
      if (listeners.isEmpty()) {
        val cb = activeCallback
        activeCallback = null
        cb
      } else {
        null
      }
    }
    if (callbackToUnregister != null) {
      runCatching { cm.unregisterNetworkCallback(callbackToUnregister) }
    }
  }

  private fun dispatch(online: Boolean) {
    val snapshot = synchronized(callbackLock) { listeners.toList() }
    snapshot.forEach { it(online) }
  }
}
