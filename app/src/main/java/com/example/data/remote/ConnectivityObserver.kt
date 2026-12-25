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

  override fun observeIsOnline(): Flow<Boolean> = callbackFlow {
    val cm = connectivityManager
    trySend(isOnline())
    if (cm == null) {
      close()
      return@callbackFlow
    }

    val callback = object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        trySend(isOnline())
      }

      override fun onLost(network: Network) {
        val active = runCatching { cm.activeNetwork }.getOrNull()
        if (active == null || active == network) {
          trySend(false)
        } else {
          trySend(isOnline())
        }
      }

      override fun onUnavailable() {
        trySend(false)
      }

      override fun onCapabilitiesChanged(
        network: Network,
        networkCapabilities: NetworkCapabilities,
      ) {
        val active = runCatching { cm.activeNetwork }.getOrNull()
        if (active == null || active == network) {
          trySend(hasUsableInternet(networkCapabilities))
        } else {
          trySend(isOnline())
        }
      }
    }

    val registered = runCatching {
      cm.registerDefaultNetworkCallback(callback)
      true
    }.getOrDefault(false)

    awaitClose {
      if (registered) {
        runCatching { cm.unregisterNetworkCallback(callback) }
      }
    }
  }.distinctUntilChanged()
}
