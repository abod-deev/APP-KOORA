package com.example.data.remote

import android.content.Context
import com.example.ui.components.Ipv4PreferredDns
import com.squareup.moshi.FromJson
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.Moshi
import com.squareup.moshi.ToJson
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

enum class FetchSource {
  NETWORK,
  HTTP_CACHE,
  REPO_CACHE,
  UNKNOWN,
}

data class ResponseMeta(
  val fetchedAtMs: Long,
  val source: FetchSource,
  val isRevalidated304: Boolean = false,
)

private class EspnScheduleScoreJsonAdapter {
  @FromJson
  fun fromJson(reader: JsonReader): EspnScheduleScoreDto? {
    return when (reader.peek()) {
      JsonReader.Token.NULL -> {
        reader.nextNull<Unit>()
        null
      }
      JsonReader.Token.STRING -> {
        val text = reader.nextString().trim()
        EspnScheduleScoreDto(text.toIntOrNull() ?: text.toDoubleOrNull()?.toInt())
      }
      JsonReader.Token.NUMBER -> {
        EspnScheduleScoreDto(reader.nextDouble().toInt())
      }
      JsonReader.Token.BEGIN_OBJECT -> {
        var displayVal: String? = null
        var numVal: Double? = null
        reader.beginObject()
        while (reader.hasNext()) {
          when (reader.nextName()) {
            "displayValue" -> displayVal = if (reader.peek() == JsonReader.Token.NULL) {
              reader.nextNull<Unit>()
              null
            } else {
              reader.nextString()
            }
            "value" -> numVal = if (reader.peek() == JsonReader.Token.NULL) {
              reader.nextNull<Unit>()
              null
            } else {
              reader.nextDouble()
            }
            else -> reader.skipValue()
          }
        }
        reader.endObject()
        EspnScheduleScoreDto(displayVal?.trim()?.toIntOrNull() ?: numVal?.toInt())
      }
      else -> {
        reader.skipValue()
        null
      }
    }
  }

  @ToJson
  fun toJson(writer: JsonWriter, value: EspnScheduleScoreDto?) {
    if (value?.intScore == null) {
      writer.nullValue()
    } else {
      writer.value(value.intScore)
    }
  }
}

private class FlexibleIntJsonAdapter {
  @FromJson
  @FlexibleInt
  fun fromJson(reader: JsonReader): Int? {
    return when (reader.peek()) {
      JsonReader.Token.NULL -> {
        reader.nextNull<Unit>()
        null
      }
      JsonReader.Token.NUMBER -> runCatching { reader.nextDouble().toInt() }.getOrNull()
      JsonReader.Token.STRING -> {
        val text = reader.nextString().trim()
        text.toIntOrNull() ?: text.toDoubleOrNull()?.toInt()
      }
      else -> {
        reader.skipValue()
        null
      }
    }
  }

  @ToJson
  fun toJson(writer: JsonWriter, @FlexibleInt value: Int?) {
    if (value == null) {
      writer.nullValue()
    } else {
      writer.value(value)
    }
  }
}

private class FlexibleBoolJsonAdapter {
  @FromJson
  @FlexibleBool
  fun fromJson(reader: JsonReader): Boolean? {
    return when (reader.peek()) {
      JsonReader.Token.NULL -> {
        reader.nextNull<Unit>()
        null
      }
      JsonReader.Token.BOOLEAN -> reader.nextBoolean()
      JsonReader.Token.NUMBER -> runCatching { reader.nextDouble() != 0.0 }.getOrNull()
      JsonReader.Token.STRING -> {
        when (reader.nextString().trim().lowercase()) {
          "true", "1", "yes" -> true
          "false", "0", "no", "" -> false
          else -> null
        }
      }
      JsonReader.Token.BEGIN_OBJECT -> {
        var result: Boolean? = null
        reader.beginObject()
        while (reader.hasNext()) {
          when (reader.nextName()) {
            "didSub", "value", "active", "subbedIn", "subbedOut" -> {
              result = when (reader.peek()) {
                JsonReader.Token.BOOLEAN -> reader.nextBoolean()
                JsonReader.Token.NUMBER -> runCatching { reader.nextDouble() != 0.0 }.getOrNull()
                JsonReader.Token.STRING -> reader.nextString().trim().equals("true", ignoreCase = true)
                JsonReader.Token.NULL -> {
                  reader.nextNull<Unit>()
                  null
                }
                else -> {
                  reader.skipValue()
                  result
                }
              }
            }
            else -> reader.skipValue()
          }
        }
        reader.endObject()
        result
      }
      else -> {
        reader.skipValue()
        null
      }
    }
  }

  @ToJson
  fun toJson(writer: JsonWriter, @FlexibleBool value: Boolean?) {
    if (value == null) {
      writer.nullValue()
    } else {
      writer.value(value)
    }
  }
}

private class FlexibleCalendarJsonAdapter {
  @FromJson
  @FlexibleCalendar
  fun fromJson(reader: JsonReader): List<String>? {
    return when (reader.peek()) {
      JsonReader.Token.NULL -> {
        reader.nextNull<Unit>()
        null
      }
      JsonReader.Token.BEGIN_ARRAY -> {
        val dates = mutableListOf<String>()
        reader.beginArray()
        while (reader.hasNext()) {
          collectCalendarToken(reader, dates)
        }
        reader.endArray()
        dates
      }
      JsonReader.Token.BEGIN_OBJECT -> {
        val dates = mutableListOf<String>()
        collectCalendarObject(reader, dates)
        dates
      }
      else -> {
        reader.skipValue()
        null
      }
    }
  }

  private fun collectCalendarToken(reader: JsonReader, out: MutableList<String>) {
    when (reader.peek()) {
      JsonReader.Token.STRING -> {
        reader.nextString().trim().takeIf { it.isNotEmpty() }?.let(out::add)
      }
      JsonReader.Token.BEGIN_OBJECT -> collectCalendarObject(reader, out)
      else -> reader.skipValue()
    }
  }

  private fun collectCalendarObject(reader: JsonReader, out: MutableList<String>) {
    reader.beginObject()
    while (reader.hasNext()) {
      when (reader.nextName()) {
        "startDate", "endDate", "value" -> {
          if (reader.peek() == JsonReader.Token.STRING) {
            reader.nextString().trim().takeIf { it.isNotEmpty() }?.let(out::add)
          } else {
            reader.skipValue()
          }
        }
        "entries" -> {
          if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
            reader.beginArray()
            while (reader.hasNext()) {
              collectCalendarToken(reader, out)
            }
            reader.endArray()
          } else {
            reader.skipValue()
          }
        }
        else -> reader.skipValue()
      }
    }
    reader.endObject()
  }

  @ToJson
  fun toJson(writer: JsonWriter, @FlexibleCalendar value: List<String>?) {
    if (value == null) {
      writer.nullValue()
      return
    }
    writer.beginArray()
    value.forEach { writer.value(it) }
    writer.endArray()
  }
}

object NetworkModule {
  private const val BASE_URL = "https://site.api.espn.com/"
  private const val HTTP_CACHE_SIZE_BYTES = 25L * 1024L * 1024L
  private const val STALE_CACHE_MARKER = "_stale_"

  private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  @Volatile
  private var httpCacheDir: File? = null

  @Volatile
  private var httpCache: Cache? = null

  internal fun extractResponseMeta(response: Response): ResponseMeta {
    val networkResp = response.networkResponse
    val cacheResp = response.cacheResponse
    return when {
      networkResp != null && networkResp.code == 304 -> {
        // HTTP 304 Not Modified: body is reused from cacheResponse. Preserve the cached body's
        // original device-clock received timestamp (never Date header or revalidation time).
        val cachedTs = cacheResp?.receivedResponseAtMillis?.takeIf { it > 0L } ?: 0L
        val source = if (cacheResp != null) FetchSource.HTTP_CACHE else FetchSource.UNKNOWN
        ResponseMeta(
          fetchedAtMs = cachedTs,
          source = source,
          isRevalidated304 = true,
        )
      }
      networkResp != null -> {
        val netTs = networkResp.receivedResponseAtMillis.takeIf { it > 0L }
          ?: response.receivedResponseAtMillis.takeIf { it > 0L }
          ?: 0L
        ResponseMeta(fetchedAtMs = netTs, source = FetchSource.NETWORK)
      }
      cacheResp != null -> {
        val cachedTs = cacheResp.receivedResponseAtMillis.takeIf { it > 0L } ?: 0L
        ResponseMeta(fetchedAtMs = cachedTs, source = FetchSource.HTTP_CACHE)
      }
      else -> ResponseMeta(fetchedAtMs = 0L, source = FetchSource.UNKNOWN)
    }
  }

  fun initialize(context: Context) {
    if (httpCacheDir == null) {
      httpCacheDir = File(context.applicationContext.cacheDir, "malaeb_http_cache")
    }
  }

  fun resetDiskCacheOnStartup(context: Context) {
    val appCache = context.applicationContext.cacheDir
    initialize(context)
    cleanupScope.launch {
      runCatching {
        appCache.listFiles()
          ?.filter { it.name.contains(STALE_CACHE_MARKER) }
          ?.forEach { stale -> runCatching { stale.deleteRecursively() } }
      }
    }
  }

  fun warmUp() {
    espnMoshi
    espnSoccerApi
    scores365Api
  }

  fun clearCache() {
    val activeCache = httpCache
    if (activeCache != null) {
      runCatching { activeCache.evictAll() }
    } else {
      runCatching {
        httpCacheDir?.listFiles()?.forEach { it.deleteRecursively() }
      }
    }
  }

  internal val espnMoshi: Moshi by lazy {
    Moshi.Builder()
      .add(EspnScheduleScoreJsonAdapter())
      .add(FlexibleIntJsonAdapter())
      .add(FlexibleBoolJsonAdapter())
      .add(FlexibleCalendarJsonAdapter())
      .addLast(KotlinJsonAdapterFactory())
      .build()
  }

  private val okHttpClient: OkHttpClient by lazy {
    val dispatcher = Dispatcher().apply {
      maxRequests = 72
      maxRequestsPerHost = 28
    }
    OkHttpClient.Builder()
      .dns(Ipv4PreferredDns)
      .dispatcher(dispatcher)
      .connectionPool(ConnectionPool(20, 3, TimeUnit.MINUTES))
      .apply {
        httpCacheDir?.let { dir ->
          runCatching { dir.mkdirs() }
          Cache(dir, HTTP_CACHE_SIZE_BYTES).also { createdCache ->
            httpCache = createdCache
            cache(createdCache)
          }
        }
      }
      .retryOnConnectionFailure(true)
      .connectTimeout(5, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .callTimeout(14, TimeUnit.SECONDS)
      .build()
  }

  private val espnRetrofit: Retrofit by lazy {
    Retrofit.Builder()
      .baseUrl(BASE_URL)
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(espnMoshi))
      .build()
  }

  val espnSoccerApi: EspnSoccerApi by lazy {
    espnRetrofit.create(EspnSoccerApi::class.java)
  }

  val espnSoccerRawApi: EspnSoccerRawApi by lazy {
    espnRetrofit.create(EspnSoccerRawApi::class.java)
  }

  val scores365Api: Scores365Api by lazy {
    Retrofit.Builder()
      .baseUrl("https://webws.365scores.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(espnMoshi))
      .build()
      .create(Scores365Api::class.java)
  }
}
