package com.example.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.size.Scale
import com.example.domain.model.MatchItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

internal object Ipv4PreferredDns : Dns {
  override fun lookup(hostname: String): List<InetAddress> {
    return sortIpv4First(Dns.SYSTEM.lookup(hostname))
  }

  internal fun sortIpv4First(addresses: List<InetAddress>): List<InetAddress> {
    if (addresses.size <= 1) return addresses
    val ipv4 = addresses.filterIsInstance<Inet4Address>()
    val others = addresses.filterNot { it is Inet4Address }
    return if (ipv4.isNotEmpty()) ipv4 + others else addresses
  }
}

internal object LogoCdnRouter {
  private const val COOLDOWN_MS = 180_000L

  private val resolvedUrlByKey = ConcurrentHashMap<String, String>()
  private val hostCooldownUntil = ConcurrentHashMap<String, Long>()
  private val notFoundAssetKeys: MutableSet<String> =
    java.util.Collections.newSetFromMap(ConcurrentHashMap())
  private val preferredHost = AtomicReference<String?>(null)

  fun markUrlSucceeded(cacheKey: String?, url: String, nowMs: Long = System.currentTimeMillis()) {
    val host = extractHost(url)
    if (host != null) {
      hostCooldownUntil.remove(host)
      preferredHost.compareAndSet(null, host)
      val currentPreferred = preferredHost.get()
      if (currentPreferred != null && isHostInCooldown(currentPreferred, nowMs)) {
        preferredHost.set(host)
      }
    }
    extractAssetKey(url)?.let { notFoundAssetKeys.remove(it) }
    if (!cacheKey.isNullOrBlank()) {
      resolvedUrlByKey[cacheKey] = url
    }
  }

  fun markHostFailed(url: String, nowMs: Long = System.currentTimeMillis()) {
    val host = extractHost(url) ?: return
    hostCooldownUntil[host] = nowMs + COOLDOWN_MS
    if (preferredHost.get() == host) {
      preferredHost.set(null)
    }
  }

  fun markHostHealthy(host: String) {
    hostCooldownUntil.remove(host)
    preferredHost.compareAndSet(null, host)
  }

  fun markPathNotFound(url: String) {
    extractAssetKey(url)?.let { notFoundAssetKeys.add(it) }
  }

  fun isSameMissingAsset(failedUrl: String, candidateUrl: String): Boolean {
    val a = extractAssetKey(failedUrl) ?: return false
    val b = extractAssetKey(candidateUrl) ?: return false
    return a == b
  }

  fun isPathKnownNotFound(url: String): Boolean {
    val key = extractAssetKey(url) ?: return false
    return key in notFoundAssetKeys
  }

  fun orderAttempts(
    cacheKey: String?,
    candidates: List<String>,
    nowMs: Long = System.currentTimeMillis(),
  ): List<String> {
    if (candidates.isEmpty()) return emptyList()
    val filtered = if (notFoundAssetKeys.isEmpty()) {
      candidates
    } else {
      candidates.filterNot { isPathKnownNotFound(it) }.ifEmpty { emptyList() }
    }
    if (filtered.size <= 1) return filtered
    val ordered = LinkedHashSet<String>(filtered.size + 1)
    if (!cacheKey.isNullOrBlank()) {
      val cached = resolvedUrlByKey[cacheKey]
      if (cached != null && !isHostInCooldown(extractHost(cached), nowMs) && !isPathKnownNotFound(cached)) {
        ordered.add(cached)
      }
    }

    val healthy = mutableListOf<String>()
    val cooledDown = mutableListOf<String>()
    val pref = preferredHost.get()

    val preferredMatches = mutableListOf<String>()
    for (candidate in filtered) {
      val host = extractHost(candidate)
      when {
        isHostInCooldown(host, nowMs) -> cooledDown.add(candidate)
        pref != null && host.equals(pref, ignoreCase = true) -> preferredMatches.add(candidate)
        else -> healthy.add(candidate)
      }
    }

    ordered.addAll(preferredMatches)
    ordered.addAll(healthy)
    ordered.addAll(cooledDown)
    return ordered.toList()
  }

  fun resetForTesting() {
    resolvedUrlByKey.clear()
    hostCooldownUntil.clear()
    notFoundAssetKeys.clear()
    preferredHost.set(null)
  }

  private fun extractAssetKey(url: String): String? {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return null
    val imgIdx = trimmed.indexOf("img=", ignoreCase = true)
    if (imgIdx >= 0) {
      val imgPath = trimmed.substring(imgIdx + 4).substringBefore('&').trim()
      if (imgPath.startsWith("/i/", ignoreCase = true)) {
        return "espn:$imgPath"
      }
    }
    val espnMarker = "espncdn.com"
    val espnIdx = trimmed.indexOf(espnMarker, ignoreCase = true)
    if (espnIdx >= 0) {
      val path = trimmed.substring(espnIdx + espnMarker.length).substringBefore('?')
      if (path.startsWith("/i/", ignoreCase = true)) {
        return "espn:$path"
      }
    }
    return "url:$trimmed"
  }

  private fun isHostInCooldown(host: String?, nowMs: Long): Boolean {
    if (host == null) return false
    val until = hostCooldownUntil[host] ?: return false
    if (nowMs >= until) {
      hostCooldownUntil.remove(host)
      return false
    }
    return true
  }

  private fun extractHost(url: String): String? = runCatching {
    URI(url).host?.lowercase()
  }.getOrNull()
}

object MalaebImageLoader {
  private const val MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  @Volatile
  private var cachedLoader: ImageLoader? = null

  @Volatile
  private var cachedOkHttp: OkHttpClient? = null

  private const val HOST_WARMUP_COOLDOWN_MS = 15_000L

  private val networkMonitorRegistered = AtomicBoolean(false)
  private val hostProbeStarted = AtomicBoolean(false)
  private val wasValidatedOnline = AtomicBoolean(false)
  private val lastWarmUpAtMs = AtomicLong(0L)

  private val _networkEpoch = MutableStateFlow(0)
  val networkEpoch: StateFlow<Int> = _networkEpoch.asStateFlow()

  fun get(context: Context): ImageLoader {
    val appContext = context.applicationContext
    ensureNetworkMonitor(appContext)
    val existing = cachedLoader
    if (existing != null) return existing
    return synchronized(this) {
      cachedLoader ?: create(appContext).also { loader ->
        cachedLoader = loader
        warmUpHostsAsync()
      }
    }
  }

  private fun isNetworkValidated(context: Context): Boolean {
    return runCatching {
      val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
      val active = cm.activeNetwork ?: return false
      hasValidatedInternet(cm.getNetworkCapabilities(active))
    }.getOrDefault(false)
  }

  private fun hasValidatedInternet(capabilities: NetworkCapabilities?): Boolean {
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

  private fun ensureNetworkMonitor(appContext: Context) {
    if (!networkMonitorRegistered.compareAndSet(false, true)) return
    wasValidatedOnline.set(isNetworkValidated(appContext))
    var registered = false
    runCatching {
      val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return@runCatching
      cm.registerDefaultNetworkCallback(
        object : ConnectivityManager.NetworkCallback() {
          private fun handleNetworkState(onlineNow: Boolean) {
            if (onlineNow) {
              if (wasValidatedOnline.compareAndSet(false, true)) {
                _networkEpoch.update { it + 1 }
                warmUpHostsAsync(force = true)
              }
            } else {
              wasValidatedOnline.set(false)
            }
          }

          override fun onAvailable(network: Network) {
            handleNetworkState(isNetworkValidated(appContext))
          }

          override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities,
          ) {
            val active = runCatching { cm.activeNetwork }.getOrNull()
            val onlineNow = if (active == null || active == network) {
              hasValidatedInternet(networkCapabilities)
            } else {
              isNetworkValidated(appContext)
            }
            handleNetworkState(onlineNow)
          }

          override fun onLost(network: Network) {
            val active = runCatching { cm.activeNetwork }.getOrNull()
            val onlineNow = if (active == null || active == network) {
              false
            } else {
              isNetworkValidated(appContext)
            }
            handleNetworkState(onlineNow)
          }
        },
      )
      registered = true
    }
    if (!registered) {
      networkMonitorRegistered.set(false)
    }
  }

  private fun warmUpHostsAsync(force: Boolean = false) {
    val now = System.currentTimeMillis()
    if (!force) {
      if (!hostProbeStarted.compareAndSet(false, true)) return
      lastWarmUpAtMs.set(now)
    } else {
      val prev = lastWarmUpAtMs.get()
      if (now - prev < HOST_WARMUP_COOLDOWN_MS) return
      if (!lastWarmUpAtMs.compareAndSet(prev, now)) return
    }
    val client = cachedOkHttp ?: return
    // a.espncdn.com supports fast HTTP/2 multiplexed delivery; probe it first to warm the shared TLS/H2 socket
    val espnHosts = listOf("a.espncdn.com", "a1.espncdn.com")
    espnHosts.forEachIndexed { index, host ->
      scope.launch {
        if (index > 0) delay(40L)
        val url = "https://$host/combiner/i?img=/i/teamlogos/soccer/500/363.png&w=128&h=128&transparent=true"
        val req = Request.Builder().url(url).head().build()
        runCatching {
          client.newCall(req).execute().use { res ->
            if (res.isSuccessful) {
              LogoCdnRouter.markHostHealthy(host)
            } else if (res.code >= 500 || res.code == 403 || res.code == 429) {
              LogoCdnRouter.markHostFailed(url)
            }
          }
        }
      }
    }
    // Also warm 365scores image CDN socket so learned competition logos render without TLS handshake delay
    scope.launch {
      val req = Request.Builder()
        .url("https://imagecache.365scores.com/image/upload/f_png,w_128,h_128,c_limit,q_auto:eco,dpr_2,d_Competitions:default.png/Competitions/7")
        .head()
        .build()
      runCatching { client.newCall(req).execute().close() }
    }
  }

  fun prefetchMatchesLogos(context: Context, matches: List<MatchItem>, maxMatches: Int = 24) {
    if (matches.isEmpty()) return
    val appContext = context.applicationContext
    val loader = get(appContext)
    scope.launch {
      val seenKeys = HashSet<String>(maxMatches * 3)
      matches.take(maxMatches).forEach { match ->
        val leagueCacheKey = buildLeagueLogoCacheKey(
          logoUrl = match.leagueLogoUrl,
          leagueSlug = match.leagueSlug,
          targetPx = 128,
        )
        if (leagueCacheKey != null && seenKeys.add(leagueCacheKey)) {
          val firstLeagueUrl = buildLeagueLogoAttemptUrls(
            logoUrl = match.leagueLogoUrl,
            leagueSlug = match.leagueSlug,
            targetPx = 128,
          ).firstOrNull()
          if (firstLeagueUrl != null) {
            val request = ImageRequest.Builder(appContext)
              .data(firstLeagueUrl)
              .memoryCacheKey(leagueCacheKey)
              .diskCacheKey(leagueCacheKey)
              .size(128, 128)
              .scale(Scale.FIT)
              .allowHardware(true)
              .listener(
                onSuccess = { _, _ -> LogoCdnRouter.markUrlSucceeded(leagueCacheKey, firstLeagueUrl) },
                onError = { _, err ->
                  if (err.throwable is CancellationException) return@listener
                  if ((err.throwable as? coil.network.HttpException)?.response?.code == 404) {
                    LogoCdnRouter.markPathNotFound(firstLeagueUrl)
                  } else if (isNetworkValidated(appContext)) {
                    LogoCdnRouter.markHostFailed(firstLeagueUrl)
                  }
                },
              )
              .build()
            loader.enqueue(request)
          }
        }

        listOf(
          Triple(match.homeTeam.logoUrl, match.homeTeam.id, 160),
          Triple(match.awayTeam.logoUrl, match.awayTeam.id, 160),
        ).forEach { (url, teamId, px) ->
          val cacheKey = buildLogoCacheKey(logoUrl = url, teamId = teamId, targetPx = px)
          if (cacheKey != null && seenKeys.add(cacheKey)) {
            val firstUrl = buildLogoAttemptUrls(
              logoUrl = url,
              teamId = teamId,
              targetPx = px,
            ).firstOrNull()
            if (firstUrl != null) {
              val request = ImageRequest.Builder(appContext)
                .data(firstUrl)
                .memoryCacheKey(cacheKey)
                .diskCacheKey(cacheKey)
                .size(px, px)
                .scale(Scale.FIT)
                .allowHardware(true)
                .listener(
                  onSuccess = { _, _ -> LogoCdnRouter.markUrlSucceeded(cacheKey, firstUrl) },
                  onError = { _, err ->
                    if (err.throwable is CancellationException) return@listener
                    if ((err.throwable as? coil.network.HttpException)?.response?.code == 404) {
                      LogoCdnRouter.markPathNotFound(firstUrl)
                    } else if (isNetworkValidated(appContext)) {
                      LogoCdnRouter.markHostFailed(firstUrl)
                    }
                  },
                )
                .build()
              loader.enqueue(request)
            }
          }
        }
      }
    }
  }

  fun create(context: Context): ImageLoader {
    val appContext = context.applicationContext
    val dispatcher = Dispatcher().apply {
      maxRequests = 64
      maxRequestsPerHost = 24
    }

    val okHttpClient = OkHttpClient.Builder()
      .dns(Ipv4PreferredDns)
      .dispatcher(dispatcher)
      .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
      .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
      .retryOnConnectionFailure(true)
      .connectTimeout(3500, TimeUnit.MILLISECONDS)
      .readTimeout(5000, TimeUnit.MILLISECONDS)
      .callTimeout(8000, TimeUnit.MILLISECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .addInterceptor { chain ->
        val rawReq = chain.request()
        val request = rawReq.newBuilder()
          .header("User-Agent", MOBILE_USER_AGENT)
          .header("Accept", "image/webp,image/png,image/jpeg,image/*;q=0.8")
          .build()
        try {
          val response = chain.proceed(request)
          if (!response.isSuccessful && (response.code >= 500 || response.code == 403 || response.code == 429)) {
            LogoCdnRouter.markHostFailed(request.url.toString())
          }
          response
        } catch (e: Exception) {
          if (!chain.call().isCanceled() && e !is CancellationException && isNetworkValidated(appContext)) {
            LogoCdnRouter.markHostFailed(request.url.toString())
          }
          throw e
        }
      }
      .build()
    cachedOkHttp = okHttpClient

    return ImageLoader.Builder(appContext)
      .okHttpClient(okHttpClient)
      .bitmapFactoryMaxParallelism(6)
      .allowHardware(true)
      .crossfade(false)
      .respectCacheHeaders(false)
      .memoryCache {
        MemoryCache.Builder(appContext)
          .maxSizePercent(0.22)
          .build()
      }
      .diskCache {
        DiskCache.Builder()
          .directory(appContext.cacheDir.resolve("malaeb_image_cache"))
          .maxSizeBytes(96L * 1024L * 1024L)
          .build()
      }
      .build()
  }

  @OptIn(coil.annotation.ExperimentalCoilApi::class)
  fun clearCaches(context: Context) {
    runCatching { cachedLoader?.memoryCache?.clear() }
    runCatching { cachedLoader?.diskCache?.clear() }
    runCatching { context.applicationContext.cacheDir.resolve("malaeb_image_cache").deleteRecursively() }
    LogoCdnRouter.resetForTesting()
  }
}
