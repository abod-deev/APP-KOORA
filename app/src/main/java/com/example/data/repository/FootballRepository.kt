package com.example.data.repository

import com.example.data.remote.ArabicFootballTranslator
import com.example.data.remote.EspnBoxscoreTeamDto
import com.example.data.remote.EspnCompetitionDto
import com.example.data.remote.EspnDetailDto
import com.example.data.remote.EspnEventDto
import com.example.data.remote.EspnKeyEventDto
import com.example.data.remote.EspnLeagueDto
import com.example.data.remote.EspnLinkDto
import com.example.data.remote.EspnMatchSummaryResponse
import com.example.data.remote.EspnRosterDto
import com.example.data.remote.EspnRosterEntryDto
import com.example.data.remote.EspnScoreboardResponse
import com.example.data.remote.EspnSoccerApi
import com.example.data.remote.EspnSoccerRawApi
import com.example.data.remote.EspnStandingsEntryDto
import com.example.data.remote.EspnStandingsResponse
import com.example.data.remote.EspnStandingsTableDto
import com.example.data.remote.EspnStatusTypeDto
import com.example.data.remote.EspnTeamScheduleCompetitionDto
import com.example.data.remote.EspnTeamScheduleEventDto
import com.example.data.remote.EspnTeamScheduleResponse
import com.example.data.remote.FetchSource
import com.example.data.remote.LeagueCatalog
import com.example.data.remote.NetworkModule
import com.example.data.remote.Scores365Api
import com.example.data.remote.Scores365CompetitionDto
import com.example.data.remote.Scores365CompetitorDto
import com.example.data.remote.Scores365GameDetailDto
import com.example.data.remote.Scores365GameSummaryDto
import com.example.data.remote.Scores365LineupMemberDto
import com.example.data.remote.Scores365RootMemberDto
import com.example.domain.model.AbsenceReasonType
import com.example.domain.model.AbsentPlayer
import com.example.domain.model.LeagueSeasonSchedule
import com.example.domain.model.LeagueStandingEntry
import com.example.domain.model.LeagueStandingGroup
import com.example.domain.model.LeagueStandingsData
import com.example.domain.model.LineupStatus
import com.example.domain.model.MatchDay
import com.example.domain.model.MatchDetailData
import com.example.domain.model.MatchEvent
import com.example.domain.model.MatchEventType
import com.example.domain.model.MatchItem
import com.example.domain.model.MatchLineupPlayer
import com.example.domain.model.MatchStatItem
import com.example.domain.model.MatchStatus
import com.example.domain.model.RecentMatchResult
import com.example.domain.model.TeamCompetitionOption
import com.example.domain.model.TeamInfo
import com.example.domain.model.TeamSeasonSchedule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import retrofit2.HttpException
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Collections
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.coroutineContext

data class LiveTodaySyncResult(
  val todayMatches: List<MatchItem>,
  val liveMatches: List<MatchItem>,
)

class FootballRepository(
  private val api: EspnSoccerApi = NetworkModule.espnSoccerApi,
  private val scores365Api: Scores365Api? = NetworkModule.scores365Api,
  private val enableLaunchCacheWarming: Boolean = false,
  private val rawApi: EspnSoccerRawApi? =
    if (api === NetworkModule.espnSoccerApi) NetworkModule.espnSoccerRawApi else null,
  private val clock: () -> Long = { System.currentTimeMillis() },
  private val todayProvider: () -> MatchDay = { MatchDay.today() },
) {
  val shouldWarmUpOnLaunch: Boolean
    get() = enableLaunchCacheWarming

  fun currentTimeMillis(): Long = clock()

  private data class FetchedPayload<T>(
    val data: T,
    val fetchedAtMs: Long,
    val source: FetchSource,
  )

  private data class CachedMatchDetail(
    val data: MatchDetailData,
    val cachedAtMs: Long,
  )

  private data class CachedScores365Day(
    val games: List<Scores365GameSummaryDto>,
    val cachedAtMs: Long,
  )

  private data class CachedLiveMatches(
    val matches: List<MatchItem>,
    val cachedAtMs: Long,
  )

  private data class CachedRawScoreboard(
    val response: EspnScoreboardResponse,
    val cachedAtMs: Long,
    val dataFetchedAtMs: Long,
    val source: FetchSource,
  )

  private data class CachedDateMatches(
    val matches: List<MatchItem>,
    val cachedAtMs: Long,
  )

  private data class CachedLeagueSeason(
    val schedule: LeagueSeasonSchedule,
    val cachedAtMs: Long,
  )

  private data class CachedLeagueStandings(
    val data: LeagueStandingsData,
    val cachedAtMs: Long,
  )

  private data class CachedTeamSeason(
    val schedule: TeamSeasonSchedule,
    val cachedAtMs: Long,
  )

  private val cachedLiveSnapshotRef = AtomicReference<CachedLiveMatches?>(null)

  private val launchWarmUpStarted = AtomicBoolean(false)

  private class CoalescedCall<V>(
    val deferred: CompletableDeferred<Result<V>>,
    val job: kotlinx.coroutines.CompletableJob,
    val waiters: AtomicInteger = AtomicInteger(0),
  )

  private val rawScoreboardCache = ConcurrentHashMap<String, CachedRawScoreboard>()
  private val inFlightScoreboards = ConcurrentHashMap<String, CoalescedCall<FetchedPayload<EspnScoreboardResponse>>>()
  private val inFlightMatchDetails = ConcurrentHashMap<String, CoalescedCall<MatchDetailData>>()
  private val inFlightStandings = ConcurrentHashMap<String, CoalescedCall<LeagueStandingsData>>()
  private val inFlightLeagueSeasons = ConcurrentHashMap<String, CoalescedCall<LeagueSeasonSchedule>>()
  private val inFlightTeamSeasons = ConcurrentHashMap<String, CoalescedCall<TeamSeasonSchedule>>()
  private val inFlightScores365Days = ConcurrentHashMap<String, CoalescedCall<List<Scores365GameSummaryDto>>>()
  private val inFlightTodayAndLive = ConcurrentHashMap<String, CoalescedCall<LiveTodaySyncResult>>()
  private val resolvedEspnLeagueCache = ConcurrentHashMap<String, EspnLeagueDto>()
  private val probedEmptyEspnLeagues: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap())

  private val dateCache = ConcurrentHashMap<String, CachedDateMatches>()
  private val matchByIdCache = ConcurrentHashMap<String, MatchItem>()
  private val matchDetailCache = ConcurrentHashMap<String, CachedMatchDetail>()
  private val leagueSeasonCache = ConcurrentHashMap<String, CachedLeagueSeason>()
  private val leagueStandingsCache = ConcurrentHashMap<String, CachedLeagueStandings>()
  private val teamSeasonCache = ConcurrentHashMap<String, CachedTeamSeason>()
  private val scores365DayCache = ConcurrentHashMap<String, CachedScores365Day>()
  private val scores365EventIdCache = ConcurrentHashMap<String, Long>()
  private val s365CompetitionSynced = AtomicBoolean(false)
  private val s365CompetitionSyncAttempted = AtomicBoolean(false)
  private val s365SyncInFlight = AtomicBoolean(false)
  private val lastS365SyncAttemptMs = AtomicLong(0L)
  private val backgroundSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _leagueLogosVersion = MutableStateFlow(0)
  val leagueLogosVersion: StateFlow<Int> = _leagueLogosVersion.asStateFlow()

  private val matchComparator: Comparator<MatchItem> =
    compareBy<MatchItem> { statusOrder(it.status) }
      .thenBy { LeagueCatalog.leaguePriority(it.leagueSlug) }
      .thenBy { it.epochMillis }

  fun clearSessionCache() {
    cachedLiveSnapshotRef.set(null)
    launchWarmUpStarted.set(false)
    s365CompetitionSynced.set(false)
    s365CompetitionSyncAttempted.set(false)
    s365SyncInFlight.set(false)
    lastS365SyncAttemptMs.set(0L)
    rawScoreboardCache.clear()
    resolvedEspnLeagueCache.clear()
    probedEmptyEspnLeagues.clear()
    dateCache.clear()
    matchByIdCache.clear()
    matchDetailCache.clear()
    leagueSeasonCache.clear()
    leagueStandingsCache.clear()
    teamSeasonCache.clear()
    scores365DayCache.clear()
    scores365EventIdCache.clear()
  }

  private fun <V> tryAcquireCoalesced(call: CoalescedCall<V>): Boolean {
    while (true) {
      val current = call.waiters.get()
      if (current <= 0) return false
      if (call.waiters.compareAndSet(current, current + 1)) return true
    }
  }

  private suspend fun <K : Any, V> runCoalesced(
    inFlightMap: ConcurrentHashMap<K, CoalescedCall<V>>,
    key: K,
    forceRefresh: Boolean,
    block: suspend () -> Result<V>,
  ): Result<V> {
    if (forceRefresh) {
      return block()
    }
    var joined = false
    val call = inFlightMap.compute(key) { _, existing ->
      if (
        existing != null &&
        !existing.deferred.isCompleted &&
        !existing.job.isCancelled &&
        !existing.job.isCompleted &&
        tryAcquireCoalesced(existing)
      ) {
        joined = true
        existing
      } else {
        joined = false
        CoalescedCall(
          deferred = CompletableDeferred<Result<V>>(),
          job = SupervisorJob(),
          waiters = AtomicInteger(1),
        )
      }
    }!!

    if (joined) {
      return try {
        call.deferred.await()
      } finally {
        if (call.waiters.decrementAndGet() == 0 && !call.deferred.isCompleted) {
          inFlightMap.remove(key, call)
          call.job.cancel()
        }
      }
    }

    val runnerContext = coroutineContext.minusKey(kotlinx.coroutines.Job) + call.job
    CoroutineScope(runnerContext).launch {
      try {
        val result = try {
          block()
        } catch (e: CancellationException) {
          inFlightMap.remove(key, call)
          call.deferred.complete(Result.failure(java.io.InterruptedIOException("Request cancelled")))
          throw e
        }
        inFlightMap.remove(key, call)
        call.deferred.complete(result)
      } finally {
        inFlightMap.remove(key, call)
        if (!call.deferred.isCompleted) {
          call.deferred.complete(Result.failure(java.io.InterruptedIOException("Request cancelled")))
        }
        call.job.complete()
      }
    }

    return try {
      call.deferred.await()
    } finally {
      if (call.waiters.decrementAndGet() == 0 && !call.deferred.isCompleted) {
        inFlightMap.remove(key, call)
        call.job.cancel()
      }
    }
  }

  internal fun activeTodayAndLiveWaiterCount(day: MatchDay): Int =
    inFlightTodayAndLive[day.toApiDateParam()]?.waiters?.get() ?: 0

  internal fun hasInFlightTodayAndLive(day: MatchDay): Boolean =
    inFlightTodayAndLive.containsKey(day.toApiDateParam())

  internal fun activeScores365WaiterCount(dayStr: String): Int =
    inFlightScores365Days[dayStr]?.waiters?.get() ?: 0

  internal fun hasInFlightScores365Day(dayStr: String): Boolean =
    inFlightScores365Days.containsKey(dayStr)

  suspend fun warmUpCacheOnLaunch(
    referenceToday: MatchDay = MatchDay.today(),
    preferredLeagueSlugs: List<String> = emptyList(),
  ) = withContext(Dispatchers.IO) {
    if (!launchWarmUpStarted.compareAndSet(false, true)) return@withContext
    try {
      delay(450L)

      val adjacentDays = listOf(referenceToday.plusDays(-1), referenceToday.plusDays(1))
      coroutineScope {
        scores365Api?.let { api365 ->
          async { syncScores365CompetitionLogos(api365) }
        }
        adjacentDays.map { day ->
          async {
            if (!isDateCacheFresh(day)) {
              runNetworkCatching { getMatchesForDate(day = day, forceRefresh = false) }
            }
          }
        }.awaitAll()
      }

      val todayMatches = getCachedMatchesForDate(referenceToday).orEmpty()
      val activeTodaySlugs = todayMatches
        .asSequence()
        .map { LeagueCatalog.canonicalSlugOrSelf(it.leagueSlug) }
        .filter { it.isNotBlank() && !isGenericLeagueSlug(it) && it != "all" }
        .distinct()
        .sortedBy { LeagueCatalog.leaguePriority(it) }
        .toList()

      val targetLeagues = (
        preferredLeagueSlugs.map { LeagueCatalog.canonicalSlugOrSelf(it) } +
          activeTodaySlugs +
          LeagueCatalog.topPresetSlugs
        )
        .filter { it.isNotBlank() && it != "all" }
        .distinct()
        .take(4)

      val standingsSem = Semaphore(2)
      coroutineScope {
        targetLeagues.map { slug ->
          async {
            if (!isLeagueStandingsFresh(slug, ttlMs = 30 * 60_000L)) {
              standingsSem.withPermit {
                runNetworkCatching { getLeagueStandings(leagueSlug = slug, forceRefresh = false) }
              }
            }
          }
        }.awaitAll()
      }

      val seasonSem = Semaphore(1)
      coroutineScope {
        targetLeagues.take(2).map { slug ->
          async {
            if (!isLeagueSeasonFresh(slug, ttlMs = 30 * 60_000L)) {
              seasonSem.withPermit {
                runNetworkCatching { getLeagueSeasonMatches(leagueSlug = slug, forceRefresh = false) }
              }
            }
          }
        }.awaitAll()
      }
    } catch (e: Exception) {
      if (e is CancellationException) throw e
      // Background launch pre-warming never surfaces errors
    }
  }

  private fun <T> retrofit2.Response<T>.toFetchedPayload(): FetchedPayload<T> {
    if (!isSuccessful) throw HttpException(this)
    val body = body() ?: throw java.io.IOException("Empty ESPN response body")
    val meta = NetworkModule.extractResponseMeta(raw())
    return FetchedPayload(
      data = body,
      fetchedAtMs = meta.fetchedAtMs,
      source = meta.source,
    )
  }

  private suspend fun fetchScoreboardPayload(
    league: String,
    dates: String,
  ): FetchedPayload<EspnScoreboardResponse> {
    val raw = rawApi
    return if (raw != null) {
      raw.getScoreboard(league = league, dates = dates).toFetchedPayload()
    } else {
      FetchedPayload(
        data = api.getScoreboard(league = league, dates = dates),
        fetchedAtMs = 0L,
        source = FetchSource.UNKNOWN,
      )
    }
  }

  private suspend fun fetchLeagueScoreboardPayload(
    league: String,
    dates: String?,
    limit: Int?,
  ): FetchedPayload<EspnScoreboardResponse> {
    val raw = rawApi
    return if (raw != null) {
      raw.getLeagueScoreboard(league = league, dates = dates, limit = limit).toFetchedPayload()
    } else {
      FetchedPayload(
        data = api.getLeagueScoreboard(league = league, dates = dates, limit = limit),
        fetchedAtMs = 0L,
        source = FetchSource.UNKNOWN,
      )
    }
  }

  private suspend fun fetchMatchSummaryPayload(
    league: String,
    eventId: String,
  ): FetchedPayload<EspnMatchSummaryResponse> {
    val raw = rawApi
    return if (raw != null) {
      raw.getMatchSummary(league = league, eventId = eventId).toFetchedPayload()
    } else {
      FetchedPayload(
        data = api.getMatchSummary(league = league, eventId = eventId),
        fetchedAtMs = 0L,
        source = FetchSource.UNKNOWN,
      )
    }
  }

  private suspend fun fetchTeamSchedulePayload(
    league: String,
    teamId: String,
    fixture: Boolean?,
  ): FetchedPayload<EspnTeamScheduleResponse> {
    val raw = rawApi
    return if (raw != null) {
      raw.getTeamSchedule(league = league, teamId = teamId, fixture = fixture).toFetchedPayload()
    } else {
      FetchedPayload(
        data = api.getTeamSchedule(league = league, teamId = teamId, fixture = fixture),
        fetchedAtMs = 0L,
        source = FetchSource.UNKNOWN,
      )
    }
  }

  private fun updateRawScoreboardCacheIfFresher(
    key: String,
    payload: FetchedPayload<EspnScoreboardResponse>,
  ) {
    val writeNow = clock()
    rawScoreboardCache.compute(key) { _, existing ->
      if (existing == null) {
        CachedRawScoreboard(
          response = payload.data,
          cachedAtMs = writeNow,
          dataFetchedAtMs = payload.fetchedAtMs,
          source = payload.source,
        )
      } else {
        val existingTs = existing.dataFetchedAtMs
        val incomingTs = payload.fetchedAtMs
        val keepExisting = when {
          existingTs > 0L && incomingTs > 0L -> incomingTs <= existingTs
          existingTs > 0L && incomingTs <= 0L -> true
          else -> false
        }
        if (keepExisting) {
          existing
        } else {
          CachedRawScoreboard(
            response = payload.data,
            cachedAtMs = writeNow,
            dataFetchedAtMs = incomingTs,
            source = payload.source,
          )
        }
      }
    }
  }

  private suspend fun fetchScoreboardCoalesced(
    league: String,
    dates: String,
    forceRefresh: Boolean,
    timeoutMs: Long = 8_000L,
  ): Result<FetchedPayload<EspnScoreboardResponse>> {
    val key = "$league|$dates"
    val now = clock()
    if (!forceRefresh) {
      rawScoreboardCache[key]?.let { cached ->
        if ((now - cached.cachedAtMs) in 0L until 15_000L) {
          return Result.success(
            FetchedPayload(
              data = cached.response,
              fetchedAtMs = cached.dataFetchedAtMs,
              source = FetchSource.REPO_CACHE,
            ),
          )
        }
      }
    }
    return runCoalesced(inFlightScoreboards, key, forceRefresh = forceRefresh) {
      runNetworkCatching {
        withTimeoutOrNull(timeoutMs) {
          fetchScoreboardPayload(league = league, dates = dates)
        } ?: throw java.net.SocketTimeoutException("Scoreboard timeout for $league")
      }.also { res ->
        res.getOrNull()?.let { payload ->
          updateRawScoreboardCacheIfFresher(key, payload)
        }
      }
    }
  }

  suspend fun getMatchesForDate(
    day: MatchDay,
    forceRefresh: Boolean = false,
    onPreliminaryMatches: (suspend (List<MatchItem>) -> Unit)? = null,
  ): Result<List<MatchItem>> = withContext(Dispatchers.IO) {
    val dateKey = day.toApiDateParam()
    if (!forceRefresh && isDateCacheFresh(day)) {
      getCachedMatchesForDate(day)?.let { cached ->
        return@withContext Result.success(cached)
      }
    }

    try {
      triggerLazyCompetitionLogoSyncIfNeeded()
      // Single lightweight request first ("all" scoreboard covers ~100 matches across leagues).
      val allResponseResult = fetchScoreboardCoalesced(
        league = "all",
        dates = dateKey,
        forceRefresh = forceRefresh,
        timeoutMs = 7_500L,
      )
      val allPayload = allResponseResult.getOrNull()
      val allRawCount = allPayload?.data?.events?.size ?: 0
      val allMatches = allPayload?.let {
        parseScoreboard(
          response = it.data,
          fallbackSlug = "all",
          fetchedAtMs = it.fetchedAtMs,
        )
      }.orEmpty()

      // Only scan the 19 tracked endpoints when "all" failed, returned empty, neared ESPN's
      // 100-event cap, or left an event completely without league/id identity ("all" / stage).
      // Minor tournaments with distinct espn.<id> slugs do NOT need 19 tracked-league scans.
      val hasOrphanAllLeagues = allMatches.any { isOrphanAllSlug(it.leagueSlug) }
      val needsTrackedFallback = allResponseResult.isFailure ||
        allMatches.isEmpty() ||
        allRawCount >= 90 ||
        hasOrphanAllLeagues

      if (allMatches.isNotEmpty() && !hasOrphanAllLeagues) {
        val prelimSorted = allMatches.sortedWith(matchComparator)
        prelimSorted.forEach { mergeMatchIntoConcurrentMap(matchByIdCache, it) }
        onPreliminaryMatches?.invoke(prelimSorted)
      }

      var trackedMaxFetchedAtMs = 0L
      val combinedMatchesRaw = if (!needsTrackedFallback) {
        resolveUnresolvedLeaguesViaSummary(allMatches)
      } else {
        val scanSemaphore = Semaphore(16)
        val trackedResults = coroutineScope {
          LeagueCatalog.trackedLeagues.map { config ->
            async {
              scanSemaphore.withPermit {
                fetchScoreboardCoalesced(
                  league = config.slug,
                  dates = dateKey,
                  forceRefresh = forceRefresh,
                  timeoutMs = 3_500L,
                ).map { payload ->
                  parseScoreboard(
                    response = payload.data,
                    fallbackSlug = config.slug,
                    fetchedAtMs = payload.fetchedAtMs,
                  ) to payload.fetchedAtMs
                }
              }
            }
          }.awaitAll()
        }

        if (allResponseResult.isFailure && trackedResults.none { it.isSuccess }) {
          throw (
            allResponseResult.exceptionOrNull()
              ?: trackedResults.firstOrNull { it.isFailure }?.exceptionOrNull()
              ?: IllegalStateException("Network error")
            )
        }

        val deduped = LinkedHashMap<String, MatchItem>()
        trackedResults.forEach { res ->
          res.getOrNull()?.let { (matches, payloadTs) ->
            if (payloadTs > trackedMaxFetchedAtMs) {
              trackedMaxFetchedAtMs = payloadTs
            }
            matches.forEach { match ->
              mergeMatchPreservingLeague(deduped, match)
            }
          }
        }
        allMatches.forEach { match ->
          mergeMatchPreservingLeague(deduped, match)
        }
        resolveUnresolvedLeaguesViaSummary(deduped.values.toList())
      }

      val combinedMatches = combinedMatchesRaw.sortedWith(matchComparator)
      val incomingFeedTs = maxOf(
        allPayload?.fetchedAtMs ?: 0L,
        trackedMaxFetchedAtMs,
        combinedMatches.maxOfOrNull { effectiveFetchedAtMs(it) } ?: 0L,
      )

      val writeNow = clock()
      val persistedMatches = dateCache.compute(dateKey) { _, existing ->
        if (existing == null || (writeNow - existing.cachedAtMs) < 0L) {
          CachedDateMatches(combinedMatches, writeNow)
        } else {
          val existingById = existing.matches.associateBy { it.id }
          val incomingIds = HashSet<String>(combinedMatches.size)
          var anyUpdated = false
          val mergedList = ArrayList<MatchItem>(existing.matches.size + combinedMatches.size)
          combinedMatches.forEach { incoming ->
            incomingIds.add(incoming.id)
            val prev = existingById[incoming.id]
            if (prev == null) {
              mergedList.add(incoming)
              anyUpdated = true
            } else {
              val protected = mergeMatchItem(existing = prev, incoming = incoming)
              mergedList.add(protected)
              if (protected != prev) anyUpdated = true
            }
          }
          existing.matches.forEach { prev ->
            if (prev.id !in incomingIds) {
              val prevTs = effectiveFetchedAtMs(prev)
              val preserveAbsent = allResponseResult.isFailure ||
                (prevTs > 0L && (incomingFeedTs <= 0L || prevTs > incomingFeedTs)) ||
                (prev.status == MatchStatus.LIVE && incomingFeedTs <= 0L)
              if (preserveAbsent) {
                mergedList.add(prev)
              } else {
                anyUpdated = true
              }
            }
          }
          val sorted = mergedList.sortedWith(matchComparator)
          CachedDateMatches(
            matches = sorted,
            cachedAtMs = if (anyUpdated) maxOf(existing.cachedAtMs, writeNow) else existing.cachedAtMs,
          )
        }
      }!!.matches
      persistedMatches.forEach { mergeMatchIntoConcurrentMap(matchByIdCache, it) }
      if (day == todayProvider()) {
        syncLiveSnapshotWithDayMatches(dayMatches = persistedMatches, updatedAtMs = writeNow)
      }
      Result.success(persistedMatches)
    } catch (e: Exception) {
      if (e is CancellationException) throw e
      if (forceRefresh) return@withContext Result.failure(e)
      val fallback = getCachedMatchesForDate(day)
      if (fallback != null) Result.success(fallback) else Result.failure(e)
    }
  }

  /**
   * Lightweight live refresh: fires "all" plus any live/unresolved tracked leagues when needed,
   * while preserving known league identities so live updates never downgrade a match back to "all".
   */
  suspend fun refreshLiveMatches(day: MatchDay): Result<List<MatchItem>> = withContext(Dispatchers.IO) {
    val dateKey = day.toApiDateParam()
    try {
      val allPayload = fetchScoreboardPayload(league = "all", dates = dateKey)
      val allRawCount = allPayload.data.events?.size ?: 0
      val freshAll = parseScoreboard(
        response = allPayload.data,
        fallbackSlug = "all",
        fetchedAtMs = allPayload.fetchedAtMs,
      )

      val existing = getCachedMatchesForDate(day).orEmpty()
      val merged = if (existing.isEmpty()) {
        freshAll
      } else {
        val byId = LinkedHashMap<String, MatchItem>(existing.size + freshAll.size)
        existing.forEach { byId[it.id] = it }
        freshAll.forEach { freshMatch ->
          mergeMatchPreservingLeague(byId, freshMatch)
        }

        val hasUnresolvedFresh = freshAll.any { isGenericLeagueSlug(it.leagueSlug) }
        if (allRawCount >= 90 || hasUnresolvedFresh) {
          val leaguesToRefresh = (
            existing
              .filter { it.status == MatchStatus.LIVE && !isGenericLeagueSlug(it.leagueSlug) }
              .map { it.leagueSlug } +
              LeagueCatalog.topPresetSlugs
            ).distinct().take(8)
          if (leaguesToRefresh.isNotEmpty()) {
            coroutineScope {
              leaguesToRefresh.map { slug ->
                async {
                  runNetworkCatching {
                    val payload = fetchScoreboardPayload(league = slug, dates = dateKey)
                    parseScoreboard(
                      response = payload.data,
                      fallbackSlug = slug,
                      fetchedAtMs = payload.fetchedAtMs,
                    )
                  }.getOrNull()
                }
              }.awaitAll().filterNotNull().forEach { list ->
                list.forEach { mergeMatchPreservingLeague(byId, it) }
              }
            }
          }
        }
        byId.values.toList()
      }.sortedWith(matchComparator)

      val writeNow = clock()
      val persisted = dateCache.compute(dateKey) { _, existing ->
        if (existing == null || (writeNow - existing.cachedAtMs) < 0L) {
          CachedDateMatches(merged, writeNow)
        } else {
          val byId = LinkedHashMap<String, MatchItem>(existing.matches.size + merged.size)
          existing.matches.forEach { byId[it.id] = it }
          var anyAdvanced = false
          merged.forEach { incoming ->
            val prev = byId[incoming.id]
            if (prev == null) {
              byId[incoming.id] = incoming
              anyAdvanced = true
            } else {
              val protected = mergeMatchItem(existing = prev, incoming = incoming)
              byId[incoming.id] = protected
              if (protected != prev) {
                anyAdvanced = true
              }
            }
          }
          val sorted = byId.values.sortedWith(matchComparator)
          CachedDateMatches(
            matches = sorted,
            cachedAtMs = if (anyAdvanced) maxOf(existing.cachedAtMs, writeNow) else existing.cachedAtMs,
          )
        }
      }!!
      val persistedMatches = persisted.matches
      persistedMatches.forEach { mergeMatchIntoConcurrentMap(matchByIdCache, it) }
      if (day == todayProvider() || cachedLiveSnapshotRef.get() != null) {
        syncLiveSnapshotWithDayMatches(dayMatches = persistedMatches, updatedAtMs = writeNow)
      }
      Result.success(persistedMatches)
    } catch (e: Exception) {
      if (e is CancellationException) throw e
      Result.failure(e)
    }
  }

  /**
   * Unified refresh for today's schedule AND live matches (across today + yesterday carryover).
   * Fires ONE "all|today" + ONE "all|yesterday" request in parallel and updates dateCache[today],
   * matchByIdCache, and cachedLiveSnapshot atomically.
   */
  suspend fun refreshTodayAndLive(
    referenceToday: MatchDay = MatchDay.today(),
    forceRefresh: Boolean = true,
  ): Result<LiveTodaySyncResult> = withContext(Dispatchers.IO) {
    val todayParam = referenceToday.toApiDateParam()
    runCoalesced(inFlightTodayAndLive, todayParam, forceRefresh = forceRefresh) {
      val yesterday = referenceToday.plusDays(-1)
      val yesterdayParam = yesterday.toApiDateParam()

      try {
        triggerLazyCompetitionLogoSyncIfNeeded()
        val (todayAllRes, yesterdayAllRes) = coroutineScope {
          val todayDef = async {
            fetchScoreboardCoalesced(league = "all", dates = todayParam, forceRefresh = forceRefresh, timeoutMs = 7_500L)
          }
          val yesterdayDef = async {
            fetchScoreboardCoalesced(league = "all", dates = yesterdayParam, forceRefresh = forceRefresh, timeoutMs = 7_500L)
          }
          todayDef.await() to yesterdayDef.await()
        }

        val todayPayload = todayAllRes.getOrNull()
        val yesterdayPayload = yesterdayAllRes.getOrNull()
        val todayMatches = todayPayload?.let {
          parseScoreboard(response = it.data, fallbackSlug = "all", fetchedAtMs = it.fetchedAtMs)
        }.orEmpty()
        val yesterdayMatches = yesterdayPayload?.let {
          parseScoreboard(response = it.data, fallbackSlug = "all", fetchedAtMs = it.fetchedAtMs)
        }.orEmpty()

        val todayRawCount = todayPayload?.data?.events?.size ?: 0
        val yesterdayRawCount = yesterdayPayload?.data?.events?.size ?: 0
        val todayHasOrphanAll = todayMatches.any { isOrphanAllSlug(it.leagueSlug) }
        val yesterdayHasOrphanLive = yesterdayMatches.any {
          it.status == MatchStatus.LIVE && isOrphanAllSlug(it.leagueSlug)
        }

        val todayNeedsTracked = todayAllRes.isFailure ||
          todayMatches.isEmpty() ||
          todayRawCount >= 90 ||
          todayHasOrphanAll
        val yesterdayNeedsTracked = yesterdayAllRes.isFailure ||
          yesterdayRawCount >= 85 ||
          yesterdayHasOrphanLive ||
          (todayNeedsTracked && yesterdayMatches.isEmpty())

        val (trackedTodayResults, trackedYesterdayResults) = if (todayNeedsTracked || yesterdayNeedsTracked) {
          val scanSemaphore = Semaphore(16)
          coroutineScope {
            val todayDef = if (todayNeedsTracked) {
              LeagueCatalog.trackedLeagues.map { config ->
                async {
                  scanSemaphore.withPermit {
                    fetchScoreboardCoalesced(
                      league = config.slug,
                      dates = todayParam,
                      forceRefresh = forceRefresh,
                      timeoutMs = 3_500L,
                    ).map { payload ->
                      parseScoreboard(
                        response = payload.data,
                        fallbackSlug = config.slug,
                        fetchedAtMs = payload.fetchedAtMs,
                      )
                    }
                  }
                }
              }
            } else {
              emptyList()
            }
            val yesterdayDef = if (yesterdayNeedsTracked) {
              LeagueCatalog.trackedLeagues.map { config ->
                async {
                  scanSemaphore.withPermit {
                    fetchScoreboardCoalesced(
                      league = config.slug,
                      dates = yesterdayParam,
                      forceRefresh = forceRefresh,
                      timeoutMs = 3_500L,
                    ).map { payload ->
                      parseScoreboard(
                        response = payload.data,
                        fallbackSlug = config.slug,
                        fetchedAtMs = payload.fetchedAtMs,
                      )
                    }
                  }
                }
              }
            } else {
              emptyList()
            }
            todayDef.awaitAll() to yesterdayDef.awaitAll()
          }
        } else {
          emptyList<Result<List<MatchItem>>>() to emptyList<Result<List<MatchItem>>>()
        }

        val todayFailedCompletely = todayAllRes.isFailure && trackedTodayResults.none { it.isSuccess }
        val yesterdayFailedCompletely = yesterdayAllRes.isFailure && trackedYesterdayResults.none { it.isSuccess }
        if (todayFailedCompletely && yesterdayFailedCompletely) {
          val firstError = todayAllRes.exceptionOrNull()
            ?: yesterdayAllRes.exceptionOrNull()
            ?: IllegalStateException("Network error")
          throw firstError
        }

        val existingTodayById = getCachedMatchesForDate(referenceToday).orEmpty().associateBy { it.id }

        val dedupedToday = LinkedHashMap<String, MatchItem>()
        trackedTodayResults.forEach { res ->
          res.getOrNull()?.forEach { match ->
            mergeMatchPreservingLeague(dedupedToday, match)
          }
        }
        todayMatches.forEach { match ->
          mergeMatchPreservingLeague(dedupedToday, match)
        }
        val todayWithIdentity = dedupedToday.values.map { fresh ->
          val prev = existingTodayById[fresh.id] ?: matchByIdCache[fresh.id]
          if (prev != null) mergeMatchItem(existing = prev, incoming = fresh) else fresh
        }

        val dedupedLive = LinkedHashMap<String, MatchItem>()
        todayWithIdentity.forEach { match ->
          if (match.status == MatchStatus.LIVE) {
            mergeMatchPreservingLeague(dedupedLive, match)
          }
        }
        trackedYesterdayResults.forEach { res ->
          res.getOrNull()?.forEach { match ->
            if (match.status == MatchStatus.LIVE) {
              mergeMatchPreservingLeague(dedupedLive, match)
            }
          }
        }
        yesterdayMatches.forEach { match ->
          if (match.status == MatchStatus.LIVE) {
            mergeMatchPreservingLeague(dedupedLive, match)
          }
        }

        val unresolvedToResolve = (todayWithIdentity + dedupedLive.values).distinctBy { it.id }
        val resolvedById = resolveUnresolvedLeaguesViaSummary(unresolvedToResolve).associateBy { it.id }

        val finalToday = if (!todayFailedCompletely) {
          todayWithIdentity
            .map { resolvedById[it.id] ?: it }
            .sortedWith(matchComparator)
        } else {
          getCachedMatchesForDate(referenceToday).orEmpty()
        }

        val finalLive = dedupedLive.values
          .map { resolvedById[it.id] ?: it }
          .map { match ->
            val prev = matchByIdCache[match.id]
            if (prev != null) mergeMatchItem(existing = prev, incoming = match) else match
          }
          .filter { it.status == MatchStatus.LIVE }
          .sortedWith(matchComparator)

        val allYesterdayById = LinkedHashMap<String, MatchItem>()
        trackedYesterdayResults.forEach { res ->
          res.getOrNull()?.forEach { match -> mergeMatchPreservingLeague(allYesterdayById, match) }
        }
        yesterdayMatches.forEach { match -> mergeMatchPreservingLeague(allYesterdayById, match) }

        val todayFetchedAtMs = todayPayload?.fetchedAtMs ?: 0L
        val yesterdayFetchedAtMs = yesterdayPayload?.fetchedAtMs ?: 0L
        val feedMaxFetchedAtMs = maxOf(
          todayFetchedAtMs,
          yesterdayFetchedAtMs,
          finalToday.maxOfOrNull { effectiveFetchedAtMs(it) } ?: 0L,
          allYesterdayById.values.maxOfOrNull { effectiveFetchedAtMs(it) } ?: 0L,
        )

        val writeNow = clock()
        val persistedToday = if (!todayFailedCompletely) {
          val entry = dateCache.compute(todayParam) { _, existing ->
            if (existing == null || (writeNow - existing.cachedAtMs) < 0L) {
              CachedDateMatches(finalToday, writeNow)
            } else {
              val existingById = existing.matches.associateBy { it.id }
              val incomingIds = HashSet<String>(finalToday.size)
              var anyUpdated = false
              val mergedList = ArrayList<MatchItem>(existing.matches.size + finalToday.size)
              finalToday.forEach { incoming ->
                incomingIds.add(incoming.id)
                val prev = existingById[incoming.id]
                if (prev == null) {
                  mergedList.add(incoming)
                  anyUpdated = true
                } else {
                  val protected = mergeMatchItem(existing = prev, incoming = incoming)
                  mergedList.add(protected)
                  if (protected != prev) anyUpdated = true
                }
              }
              val todayFeedTs = maxOf(
                todayFetchedAtMs,
                finalToday.maxOfOrNull { effectiveFetchedAtMs(it) } ?: 0L,
              )
              existing.matches.forEach { prev ->
                if (prev.id !in incomingIds) {
                  val prevTs = effectiveFetchedAtMs(prev)
                  val preserveAbsent = todayAllRes.isFailure ||
                    (prevTs > 0L && (todayFeedTs <= 0L || prevTs > todayFeedTs)) ||
                    (prev.status == MatchStatus.LIVE && todayFeedTs <= 0L)
                  if (preserveAbsent) {
                    mergedList.add(prev)
                  } else {
                    anyUpdated = true
                  }
                }
              }
              val sorted = mergedList.sortedWith(matchComparator)
              CachedDateMatches(
                matches = sorted,
                cachedAtMs = if (anyUpdated) maxOf(existing.cachedAtMs, writeNow) else existing.cachedAtMs,
              )
            }
          }!!
          entry.matches.also { list ->
            list.forEach { mergeMatchIntoConcurrentMap(matchByIdCache, it) }
          }
        } else {
          finalToday
        }

        val incomingLiveContextById = LinkedHashMap<String, MatchItem>()
        allYesterdayById.values.forEach { match ->
          mergeMatchPreservingLeague(incomingLiveContextById, resolvedById[match.id] ?: match)
        }
        persistedToday.forEach { match ->
          mergeMatchPreservingLeague(incomingLiveContextById, match)
        }
        finalLive.forEach { match ->
          mergeMatchPreservingLeague(incomingLiveContextById, match)
        }

        val bothFeedsSucceeded = !todayFailedCompletely && !yesterdayFailedCompletely
        val minSucceededFeedTs = when {
          todayFailedCompletely -> yesterdayFetchedAtMs
          yesterdayFailedCompletely -> todayFetchedAtMs
          else -> minOf(todayFetchedAtMs, yesterdayFetchedAtMs)
        }

        val persistedLive = cachedLiveSnapshotRef.updateAndGet { current ->
          val mergedLive = LinkedHashMap<String, MatchItem>()
          val handledIds = HashSet<String>()
          var rejectedStale = false
          current?.matches.orEmpty().forEach { oldLive ->
            handledIds.add(oldLive.id)
            val incoming = incomingLiveContextById[oldLive.id]
            if (incoming != null) {
              val merged = mergeMatchItem(existing = oldLive, incoming = incoming)
              if (merged == oldLive && incoming != oldLive) {
                rejectedStale = true
              }
              if (merged.status == MatchStatus.LIVE) {
                mergedLive[merged.id] = merged
              }
            } else {
              val oldTs = effectiveFetchedAtMs(oldLive)
              val canSafelyDropAbsent = bothFeedsSucceeded &&
                minSucceededFeedTs > 0L &&
                oldTs > 0L &&
                minSucceededFeedTs > oldTs
              if (!canSafelyDropAbsent) {
                mergedLive[oldLive.id] = oldLive
              }
            }
          }
          finalLive.forEach { match ->
            if (match.id !in handledIds && match.status == MatchStatus.LIVE) {
              val existingGlobal = matchByIdCache[match.id]
              val merged = if (existingGlobal != null) mergeMatchItem(existing = existingGlobal, incoming = match) else match
              if (merged.status == MatchStatus.LIVE) {
                mergeMatchPreservingLeague(mergedLive, merged)
              }
            }
          }
          val sortedLive = mergedLive.values.sortedWith(matchComparator)
          val newCachedAtMs = when {
            current == null -> if (todayFailedCompletely) 0L else writeNow
            (writeNow - current.cachedAtMs) < 0L -> writeNow
            todayFailedCompletely -> current.cachedAtMs
            rejectedStale && sortedLive == current.matches -> current.cachedAtMs
            else -> maxOf(current.cachedAtMs, writeNow)
          }
          CachedLiveMatches(
            matches = sortedLive,
            cachedAtMs = newCachedAtMs,
          )
        }!!.matches

        persistedLive.forEach { mergeMatchIntoConcurrentMap(matchByIdCache, it) }
        if (todayFailedCompletely && (forceRefresh || getCachedMatchesForDate(referenceToday) == null)) {
          val todayError = todayAllRes.exceptionOrNull()
            ?: trackedTodayResults.firstNotNullOfOrNull { it.exceptionOrNull() }
            ?: IllegalStateException("Today schedule refresh failed")
          return@runCoalesced Result.failure(todayError)
        }
        Result.success(
          LiveTodaySyncResult(
            todayMatches = persistedToday,
            liveMatches = persistedLive,
          ),
        )
      } catch (e: Exception) {
        if (e is CancellationException) throw e
        if (forceRefresh) {
          return@runCoalesced Result.failure(e)
        }
        val cachedToday = getCachedMatchesForDate(referenceToday)
        val cachedLive = getCachedLiveMatches()
        if (cachedToday != null && cachedLive != null) {
          Result.success(LiveTodaySyncResult(todayMatches = cachedToday, liveMatches = cachedLive))
        } else {
          Result.failure(e)
        }
      }
    }
  }

  /**
   * Fetches all currently live (unfinished) matches across both [today] and [yesterday] (to keep
   * late-night matches like 11:00 PM kickoffs visible after midnight at 12:00 AM+). Also scans
   * tracked leagues if ESPN's "all" feed fails, is empty, has unresolved leagues, or nears its cap.
   */
  suspend fun getLiveMatches(
    forceRefresh: Boolean = false,
    referenceToday: MatchDay = MatchDay.today(),
  ): Result<List<MatchItem>> = withContext(Dispatchers.IO) {
    val now = clock()
    val cached = cachedLiveSnapshotRef.get()
    if (!forceRefresh && cached != null && (now - cached.cachedAtMs) in 0L until 20_000L) {
      return@withContext Result.success(cached.matches)
    }

    val yesterday = referenceToday.plusDays(-1)
    val todayParam = referenceToday.toApiDateParam()
    val yesterdayParam = yesterday.toApiDateParam()

    try {
      val (todayAllRes, yesterdayAllRes) = coroutineScope {
        val todayDef = async {
          fetchScoreboardCoalesced(league = "all", dates = todayParam, forceRefresh = forceRefresh, timeoutMs = 7_500L)
        }
        val yesterdayDef = async {
          fetchScoreboardCoalesced(league = "all", dates = yesterdayParam, forceRefresh = forceRefresh, timeoutMs = 7_500L)
        }
        todayDef.await() to yesterdayDef.await()
      }

      val todayPayload = todayAllRes.getOrNull()
      val yesterdayPayload = yesterdayAllRes.getOrNull()
      val todayMatches = todayPayload?.let {
        parseScoreboard(response = it.data, fallbackSlug = "all", fetchedAtMs = it.fetchedAtMs)
      }.orEmpty()
      val yesterdayMatches = yesterdayPayload?.let {
        parseScoreboard(response = it.data, fallbackSlug = "all", fetchedAtMs = it.fetchedAtMs)
      }.orEmpty()

      val allFailed = todayAllRes.isFailure && yesterdayAllRes.isFailure
      val todayRawCount = todayPayload?.data?.events?.size ?: 0
      val yesterdayRawCount = yesterdayPayload?.data?.events?.size ?: 0
      val hasOrphanLiveAll = (todayMatches + yesterdayMatches).any {
        it.status == MatchStatus.LIVE && isOrphanAllSlug(it.leagueSlug)
      }

      val needsTrackedScan = allFailed ||
        hasOrphanLiveAll ||
        todayRawCount >= 85 ||
        yesterdayRawCount >= 85 ||
        (todayMatches.isEmpty() && yesterdayMatches.isEmpty())

      val extraTrackedMatches = if (needsTrackedScan) {
        val scanSemaphore = Semaphore(16)
        coroutineScope {
          val todayDeferred = LeagueCatalog.trackedLeagues.map { config ->
            async {
              scanSemaphore.withPermit {
                fetchScoreboardCoalesced(
                  league = config.slug,
                  dates = todayParam,
                  forceRefresh = forceRefresh,
                  timeoutMs = 3_500L,
                ).getOrNull()?.let { payload ->
                  parseScoreboard(
                    response = payload.data,
                    fallbackSlug = config.slug,
                    fetchedAtMs = payload.fetchedAtMs,
                  )
                }.orEmpty()
              }
            }
          }
          val yesterdayDeferred = if (yesterdayRawCount >= 85 || allFailed || yesterdayMatches.isEmpty() ||
            yesterdayMatches.any { it.status == MatchStatus.LIVE && isOrphanAllSlug(it.leagueSlug) }
          ) {
            LeagueCatalog.trackedLeagues.map { config ->
              async {
                scanSemaphore.withPermit {
                  fetchScoreboardCoalesced(
                    league = config.slug,
                    dates = yesterdayParam,
                    forceRefresh = forceRefresh,
                    timeoutMs = 3_500L,
                  ).getOrNull()?.let { payload ->
                    parseScoreboard(
                      response = payload.data,
                      fallbackSlug = config.slug,
                      fetchedAtMs = payload.fetchedAtMs,
                    )
                  }.orEmpty()
                }
              }
            }
          } else {
            emptyList()
          }
          todayDeferred.awaitAll().flatten() + yesterdayDeferred.awaitAll().flatten()
        }
      } else {
        emptyList()
      }

      if (allFailed && extraTrackedMatches.isEmpty()) {
        val firstError = todayAllRes.exceptionOrNull()
          ?: yesterdayAllRes.exceptionOrNull()
          ?: IllegalStateException("Network error")
        throw firstError
      }

      val dedupedLive = LinkedHashMap<String, MatchItem>()
      extraTrackedMatches.forEach { match ->
        if (match.status == MatchStatus.LIVE) {
          mergeMatchPreservingLeague(dedupedLive, match)
        }
      }
      (todayMatches + yesterdayMatches).forEach { match ->
        if (match.status == MatchStatus.LIVE) {
          mergeMatchPreservingLeague(dedupedLive, match)
        }
      }

      val resolvedLive = resolveUnresolvedLeaguesViaSummary(dedupedLive.values.toList())
      val mergedResolvedLive = resolvedLive.map { mergeMatchIntoConcurrentMap(matchByIdCache, it) }
        .filter { it.status == MatchStatus.LIVE }

      val writeNow = clock()
      syncTodayDateCacheIfPresent(
        todayParam = todayParam,
        incomingMatches = todayMatches + mergedResolvedLive,
        updatedAtMs = writeNow,
      )

      val incomingAllById = LinkedHashMap<String, MatchItem>()
      (todayMatches + yesterdayMatches + extraTrackedMatches + mergedResolvedLive).forEach { match ->
        mergeMatchPreservingLeague(incomingAllById, match)
      }
      val todayFailed = todayAllRes.isFailure && extraTrackedMatches.isEmpty()
      val yesterdayFailed = yesterdayAllRes.isFailure && extraTrackedMatches.isEmpty()
      val bothSucceeded = !todayFailed && !yesterdayFailed
      val minFeedTs = minOf(todayPayload?.fetchedAtMs ?: 0L, yesterdayPayload?.fetchedAtMs ?: 0L)

      val liveList = cachedLiveSnapshotRef.updateAndGet { current ->
        val mergedLive = LinkedHashMap<String, MatchItem>()
        val handledIds = HashSet<String>()
        var rejectedStale = false
        current?.matches.orEmpty().forEach { oldLive ->
          handledIds.add(oldLive.id)
          val incoming = incomingAllById[oldLive.id]
          if (incoming != null) {
            val merged = mergeMatchItem(existing = oldLive, incoming = incoming)
            if (merged == oldLive && incoming != oldLive) {
              rejectedStale = true
            }
            if (merged.status == MatchStatus.LIVE) {
              mergedLive[merged.id] = merged
            }
          } else {
            val oldTs = effectiveFetchedAtMs(oldLive)
            val canSafelyDropAbsent = bothSucceeded && minFeedTs > 0L && oldTs > 0L && minFeedTs > oldTs
            if (!canSafelyDropAbsent) {
              mergedLive[oldLive.id] = oldLive
            }
          }
        }
        mergedResolvedLive.forEach { match ->
          if (match.id !in handledIds && match.status == MatchStatus.LIVE) {
            mergeMatchPreservingLeague(mergedLive, match)
          }
        }
        val sortedLive = mergedLive.values.sortedWith(matchComparator)
        val newCachedAtMs = when {
          current == null || (writeNow - current.cachedAtMs) < 0L -> writeNow
          rejectedStale && sortedLive == current.matches -> current.cachedAtMs
          else -> maxOf(current.cachedAtMs, writeNow)
        }
        CachedLiveMatches(
          matches = sortedLive,
          cachedAtMs = newCachedAtMs,
        )
      }!!.matches
      Result.success(liveList)
    } catch (e: Exception) {
      if (e is CancellationException) throw e
      val fallback = getCachedLiveMatches()
      if (fallback != null) Result.success(fallback) else Result.failure(e)
    }
  }

  private fun syncTodayDateCacheIfPresent(
    todayParam: String,
    incomingMatches: List<MatchItem>,
    updatedAtMs: Long,
  ) {
    if (incomingMatches.isEmpty()) return
    val incomingById = LinkedHashMap<String, MatchItem>(incomingMatches.size)
    incomingMatches.forEach { mergeMatchPreservingLeague(incomingById, it) }

    dateCache.computeIfPresent(todayParam) { _, existing ->
      var updatedAny = false
      val mergedList = existing.matches.map { prev ->
        val incoming = incomingById[prev.id]
        if (incoming == null) {
          prev
        } else {
          val merged = mergeMatchItem(existing = prev, incoming = incoming)
          if (merged != prev) {
            updatedAny = true
          }
          merged
        }
      }
      if (!updatedAny) {
        existing
      } else {
        CachedDateMatches(
          matches = mergedList.sortedWith(matchComparator),
          cachedAtMs = existing.cachedAtMs.coerceAtLeast(updatedAtMs),
        )
      }
    }
  }

  private fun syncLiveSnapshotWithDayMatches(
    dayMatches: List<MatchItem>,
    updatedAtMs: Long,
  ) {
    val dayById = dayMatches.associateBy { it.id }
    cachedLiveSnapshotRef.updateAndGet { current ->
      if (current == null && dayMatches.none { it.status == MatchStatus.LIVE }) {
        return@updateAndGet null
      }
      val prevLive = current?.matches.orEmpty()
      val mergedLive = LinkedHashMap<String, MatchItem>()
      val handledIds = HashSet<String>()
      var rejectedStale = false
      prevLive.forEach { oldLive ->
        handledIds.add(oldLive.id)
        val updated = dayById[oldLive.id]
        val merged = if (updated != null) {
          val m = mergeMatchItem(existing = oldLive, incoming = updated)
          if (m == oldLive && updated != oldLive) {
            rejectedStale = true
          }
          m
        } else {
          oldLive
        }
        if (merged.status == MatchStatus.LIVE) {
          mergedLive[merged.id] = merged
        }
      }
      dayMatches.forEach { match ->
        if (match.id !in handledIds && match.status == MatchStatus.LIVE) {
          mergeMatchPreservingLeague(mergedLive, match)
        }
      }
      val sortedLive = mergedLive.values.sortedWith(matchComparator)
      val newCachedAtMs = when {
        current == null || (updatedAtMs - current.cachedAtMs) < 0L -> updatedAtMs
        sortedLive != current.matches -> maxOf(current.cachedAtMs, updatedAtMs)
        rejectedStale -> current.cachedAtMs
        else -> current.cachedAtMs
      }
      CachedLiveMatches(
        matches = sortedLive,
        cachedAtMs = newCachedAtMs,
      )
    }
  }

  fun getCachedMatchesForDate(day: MatchDay): List<MatchItem>? =
    dateCache[day.toApiDateParam()]?.matches

  fun isDateCacheFresh(day: MatchDay, nowMs: Long? = null): Boolean {
    val effectiveNow = nowMs ?: clock()
    val entry = dateCache[day.toApiDateParam()] ?: return false
    val ageMs = effectiveNow - entry.cachedAtMs
    if (ageMs < 0L) return false
    return if (day == todayProvider()) {
      val hasActiveOrImminent = entry.matches.any {
        it.status == MatchStatus.LIVE ||
          it.status == MatchStatus.SUSPENDED ||
          (it.status == MatchStatus.UPCOMING &&
            it.epochMillis in (effectiveNow - 3 * 3_600_000L)..(effectiveNow + 1_200_000L))
      }
      ageMs < if (hasActiveOrImminent) 45_000L else 180_000L
    } else {
      ageMs < 30 * 60_000L
    }
  }

  fun getCachedLiveMatches(): List<MatchItem>? = cachedLiveSnapshotRef.get()?.matches

  fun isLiveCacheFresh(ttlMs: Long = 20_000L, nowMs: Long = clock()): Boolean {
    val entry = cachedLiveSnapshotRef.get() ?: return false
    return (nowMs - entry.cachedAtMs) in 0L until ttlMs
  }

  fun getCachedMatch(matchId: String): MatchItem? = matchByIdCache[matchId]

  fun getCachedMatchDetail(eventId: String): MatchDetailData? = matchDetailCache[eventId]?.data

  fun isMatchDetailFresh(
    eventId: String,
    ttlMs: Long = 30_000L,
    nowMs: Long = clock(),
  ): Boolean {
    val entry = matchDetailCache[eventId] ?: return false
    val ageMs = nowMs - entry.cachedAtMs
    if (ageMs !in 0L until ttlMs) return false
    val newerMatch = matchByIdCache[eventId]
    if (newerMatch != null) {
      val detailMatch = entry.data.match
      if ((newerMatch.fetchedAtMs > 0L && (detailMatch.fetchedAtMs <= 0L || detailMatch.fetchedAtMs < newerMatch.fetchedAtMs)) ||
        newerMatch.status != detailMatch.status ||
        newerMatch.homeTeam.score != detailMatch.homeTeam.score ||
        newerMatch.awayTeam.score != detailMatch.awayTeam.score
      ) {
        return false
      }
    }
    return true
  }

  fun recommendedDetailTtlMs(
    detail: MatchDetailData?,
    nowMs: Long = clock(),
  ): Long {
    if (detail == null) return 0L
    val match = detail.match
    if (match.status == MatchStatus.FINISHED ||
      match.status == MatchStatus.CANCELED
    ) {
      return 30 * 60_000L
    }
    if (match.status == MatchStatus.POSTPONED) {
      return 4 * 60_000L
    }
    if (match.status == MatchStatus.ABANDONED) {
      return 5 * 60_000L
    }
    if (match.status == MatchStatus.SUSPENDED) {
      return 50_000L
    }
    if (match.status == MatchStatus.UNKNOWN) {
      return 3 * 60_000L
    }
    if (match.status == MatchStatus.LIVE) {
      return 25_000L
    }
    val msUntilKickoff = if (match.epochMillis > 0L) match.epochMillis - nowMs else Long.MAX_VALUE
    if (msUntilKickoff <= 75 * 60_000L && detail.lineupStatus != LineupStatus.OFFICIAL) {
      return 25_000L
    }
    if (detail.lineupStatus == LineupStatus.NONE) {
      return 60_000L
    }
    return 3 * 60_000L
  }

  fun getCachedLeagueSeason(leagueSlug: String): LeagueSeasonSchedule? {
    val effectiveSlug = canonicalLeagueQuerySlug(leagueSlug)
    return (leagueSeasonCache[effectiveSlug] ?: leagueSeasonCache[leagueSlug])?.schedule
  }

  fun isLeagueSeasonFresh(
    leagueSlug: String,
    ttlMs: Long = 30 * 60_000L,
    nowMs: Long = clock(),
  ): Boolean {
    val effectiveSlug = canonicalLeagueQuerySlug(leagueSlug)
    val entry = leagueSeasonCache[effectiveSlug] ?: leagueSeasonCache[leagueSlug] ?: return false
    val hasLiveMatch = entry.schedule.matches.any { it.status == MatchStatus.LIVE } ||
      matchByIdCache.values.any {
        LeagueCatalog.canonicalSlugOrSelf(it.leagueSlug) == effectiveSlug && it.status == MatchStatus.LIVE
      }
    val effectiveTtl = if (hasLiveMatch) minOf(ttlMs, 90_000L) else ttlMs
    return (nowMs - entry.cachedAtMs) in 0L until effectiveTtl
  }

  fun getCachedLeagueStandings(leagueSlug: String): LeagueStandingsData? {
    val effectiveSlug = canonicalLeagueQuerySlug(leagueSlug)
    return (leagueStandingsCache[effectiveSlug] ?: leagueStandingsCache[leagueSlug])?.data
  }

  fun isLeagueStandingsFresh(
    leagueSlug: String,
    ttlMs: Long = 30 * 60_000L,
    nowMs: Long = clock(),
  ): Boolean {
    val effectiveSlug = canonicalLeagueQuerySlug(leagueSlug)
    val entry = leagueStandingsCache[effectiveSlug] ?: leagueStandingsCache[leagueSlug] ?: return false
    val hasLiveLeagueMatch = matchByIdCache.values.any {
      LeagueCatalog.canonicalSlugOrSelf(it.leagueSlug) == effectiveSlug && it.status == MatchStatus.LIVE
    }
    val effectiveTtl = if (hasLiveLeagueMatch) minOf(ttlMs, 120_000L) else ttlMs
    return (nowMs - entry.cachedAtMs) in 0L until effectiveTtl
  }

  fun getCachedTeamSeason(teamId: String): TeamSeasonSchedule? = teamSeasonCache[teamId]?.schedule

  fun isTeamSeasonFresh(
    teamId: String,
    ttlMs: Long = 30 * 60_000L,
    nowMs: Long = clock(),
  ): Boolean {
    val entry = teamSeasonCache[teamId] ?: return false
    val hasLiveMatch = entry.schedule.matches.any { it.status == MatchStatus.LIVE } ||
      matchByIdCache.values.any {
        (it.homeTeam.id == teamId || it.awayTeam.id == teamId) && it.status == MatchStatus.LIVE
      }
    val effectiveTtl = if (hasLiveMatch) minOf(ttlMs, 90_000L) else ttlMs
    return (nowMs - entry.cachedAtMs) in 0L until effectiveTtl
  }

  fun getCachedTeamInfo(teamId: String): TeamInfo? {
    if (teamId.isBlank()) return null
    for (match in matchByIdCache.values) {
      if (match.homeTeam.id == teamId) return match.homeTeam
      if (match.awayTeam.id == teamId) return match.awayTeam
    }
    getCachedTeamSeason(teamId)?.let { cached ->
      return TeamInfo(
        id = cached.teamId,
        name = cached.teamName,
        arabicName = cached.teamArabicName,
        abbreviation = "",
        logoUrl = cached.teamLogoUrl,
        score = null,
        isWinner = false,
        record = cached.recordSummary,
      )
    }
    return null
  }

  suspend fun getLeagueStandings(
    leagueSlug: String,
    forceRefresh: Boolean = false,
  ): Result<LeagueStandingsData> = withContext(Dispatchers.IO) {
    val effectiveSlug = canonicalLeagueQuerySlug(leagueSlug)
    if (!forceRefresh && isLeagueStandingsFresh(effectiveSlug)) {
      getCachedLeagueStandings(effectiveSlug)?.let { cached ->
        return@withContext Result.success(cached)
      }
    }

    runCoalesced(inFlightStandings, effectiveSlug, forceRefresh = forceRefresh) {
      try {
        val response = api.getLeagueStandings(league = effectiveSlug)
        val groups = parseStandingsGroups(response = response, leagueSlug = effectiveSlug)
        val cachedSeason = getCachedLeagueSeason(effectiveSlug)
        val resolvedName = LeagueCatalog.arabicLeagueName(
          effectiveSlug,
          response.name ?: cachedSeason?.leagueArabicName ?: effectiveSlug,
        )
        val resolvedLogo = cachedSeason?.leagueLogoUrl
          ?: LeagueCatalog.fallbackLeagueLogoUrl(effectiveSlug)
        val rawSeasonLabel = response.children
          ?.firstNotNullOfOrNull { it.standings?.seasonDisplayName?.takeIf { s -> s.isNotBlank() } }
          ?: response.standings?.seasonDisplayName?.takeIf { it.isNotBlank() }
        val seasonLabel = formatArabicSeasonLabel(rawSeasonLabel, effectiveSlug)

        val data = LeagueStandingsData(
          leagueSlug = effectiveSlug,
          leagueArabicName = resolvedName,
          leagueLogoUrl = resolvedLogo,
          seasonDisplayName = seasonLabel,
          groups = groups,
        )
        if (groups.any { it.entries.isNotEmpty() }) {
          leagueStandingsCache[effectiveSlug] = CachedLeagueStandings(data, clock())
        }
        Result.success(data)
      } catch (e: HttpException) {
        if (e.code() == 400 || e.code() == 404) {
          val cachedSeason = getCachedLeagueSeason(effectiveSlug)
          val emptyData = LeagueStandingsData(
            leagueSlug = effectiveSlug,
            leagueArabicName = LeagueCatalog.arabicLeagueName(
              effectiveSlug,
              cachedSeason?.leagueArabicName ?: effectiveSlug,
            ),
            leagueLogoUrl = cachedSeason?.leagueLogoUrl
              ?: LeagueCatalog.fallbackLeagueLogoUrl(effectiveSlug),
            seasonDisplayName = null,
            groups = emptyList(),
          )
          Result.success(emptyData)
        } else {
          if (forceRefresh) return@runCoalesced Result.failure(e)
          val cached = getCachedLeagueStandings(effectiveSlug)
          if (cached != null) Result.success(cached) else Result.failure(e)
        }
      } catch (e: Exception) {
        if (e is CancellationException) throw e
        if (forceRefresh) return@runCoalesced Result.failure(e)
        val cached = getCachedLeagueStandings(effectiveSlug)
        if (cached != null) Result.success(cached) else Result.failure(e)
      }
    }
  }

  private fun parseStandingsGroups(
    response: EspnStandingsResponse,
    leagueSlug: String,
  ): List<LeagueStandingGroup> {
    val result = mutableListOf<LeagueStandingGroup>()
    response.children.orEmpty().forEach { child ->
      val table = child.standings ?: return@forEach
      val entries = parseStandingEntries(table = table, leagueSlug = leagueSlug)
      if (entries.isNotEmpty()) {
        val rawGroupName = child.name ?: table.displayName ?: table.name
        result += LeagueStandingGroup(
          groupName = LeagueCatalog.translateStandingGroupName(rawGroupName),
          entries = entries,
        )
      }
    }

    if (result.isEmpty()) {
      response.standings?.let { table ->
        val entries = parseStandingEntries(table = table, leagueSlug = leagueSlug)
        if (entries.isNotEmpty()) {
          result += LeagueStandingGroup(
            groupName = LeagueCatalog.translateStandingGroupName(table.displayName ?: table.name),
            entries = entries,
          )
        }
      }
    }
    return result
  }

  private fun parseStandingEntries(
    table: EspnStandingsTableDto,
    leagueSlug: String,
  ): List<LeagueStandingEntry> {
    return table.entries.orEmpty().mapIndexedNotNull { idx, entry ->
      parseStandingEntry(entry = entry, fallbackRank = idx + 1, leagueSlug = leagueSlug)
    }.sortedBy { it.rank }
  }

  private fun parseStandingEntry(
    entry: EspnStandingsEntryDto,
    fallbackRank: Int,
    leagueSlug: String,
  ): LeagueStandingEntry? {
    val team = entry.team ?: return null
    val statsByName = entry.stats.orEmpty()
      .mapNotNull { stat ->
        val key = stat.name?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        key to stat
      }
      .toMap()

    fun statInt(vararg keys: String): Int? {
      for (key in keys) {
        val stat = statsByName[key] ?: continue
        stat.value?.let { return it.toInt() }
        stat.displayValue
          ?.replace("+", "")
          ?.trim()
          ?.toIntOrNull()
          ?.let { return it }
      }
      return null
    }

    val rank = statInt("rank") ?: entry.note?.rank ?: fallbackRank
    val played = statInt("gamesplayed", "played") ?: 0
    val won = statInt("wins", "won") ?: 0
    val drawn = statInt("ties", "draws", "drawn") ?: 0
    val lost = statInt("losses", "lost") ?: 0
    val gf = statInt("pointsfor", "goalsfor", "gf") ?: 0
    val ga = statInt("pointsagainst", "goalsagainst", "ga") ?: 0
    val gd = statInt("pointdifferential", "goaldifferential", "gd") ?: (gf - ga)
    val pts = statInt("points", "pts") ?: (won * 3 + drawn)

    val rawName = team.displayName ?: team.name ?: return null
    val teamId = team.id ?: "standing_${leagueSlug}_$rank"

    return LeagueStandingEntry(
      rank = rank,
      teamId = teamId,
      teamName = rawName,
      teamArabicName = LeagueCatalog.arabicTeamName(rawName, team.shortDisplayName),
      teamLogoUrl = resolveTeamLogo(team),
      played = played,
      won = won,
      drawn = drawn,
      lost = lost,
      goalsFor = gf,
      goalsAgainst = ga,
      goalDifference = gd,
      points = pts,
      zoneLabel = LeagueCatalog.translateStandingNote(entry.note?.description),
      zoneColorHex = LeagueCatalog.resolveStandingZoneColorHex(
        description = entry.note?.description,
        rawColor = entry.note?.color,
      ),
    )
  }

  suspend fun getTeamSeasonMatches(
    teamId: String,
    hintLeagueSlug: String = "all",
    teamName: String = "",
    teamArabicName: String = "",
    teamLogoUrl: String? = null,
    forceRefresh: Boolean = false,
  ): Result<TeamSeasonSchedule> = withContext(Dispatchers.IO) {
    val cleanTeamId = teamId.trim()
    if (!forceRefresh && isTeamSeasonFresh(cleanTeamId)) {
      getCachedTeamSeason(cleanTeamId)?.let { cached ->
        return@withContext Result.success(cached)
      }
    }

    runCoalesced(inFlightTeamSeasons, cleanTeamId, forceRefresh = forceRefresh) {
      try {
        val canonicalHintSlug = LeagueCatalog.canonicalSlugOrSelf(hintLeagueSlug).ifBlank { "all" }
      val (pastAllRes, upcomingAllRes) = coroutineScope {
        val pastDeferred = async {
          runNetworkCatching { fetchTeamSchedulePayload(league = "all", teamId = cleanTeamId, fixture = null) }
        }
        val upcomingDeferred = async {
          runNetworkCatching { fetchTeamSchedulePayload(league = "all", teamId = cleanTeamId, fixture = true) }
        }
        pastDeferred.await() to upcomingDeferred.await()
      }

      val initialResponses = mutableListOf<FetchedPayload<EspnTeamScheduleResponse>>()
      pastAllRes.getOrNull()?.let { initialResponses += it }
      upcomingAllRes.getOrNull()?.let { initialResponses += it }

      val totalAllEvents = initialResponses.sumOf { it.data.events?.size ?: 0 }
      val upcomingAllEvents = upcomingAllRes.getOrNull()?.data?.events?.size ?: 0
      val allFailed = pastAllRes.isFailure && upcomingAllRes.isFailure
      val needsHintAll = allFailed || totalAllEvents == 0
      val needsHintUpcomingOnly = !needsHintAll && (upcomingAllRes.isFailure || upcomingAllEvents == 0)

      val responses = if (needsHintAll &&
        canonicalHintSlug.isNotBlank() &&
        canonicalHintSlug != "all"
      ) {
        val (hintPastRes, hintUpcomingRes) = coroutineScope {
          val pastDef = async {
            runNetworkCatching { fetchTeamSchedulePayload(league = canonicalHintSlug, teamId = cleanTeamId, fixture = null) }
          }
          val upcomingDef = async {
            runNetworkCatching { fetchTeamSchedulePayload(league = canonicalHintSlug, teamId = cleanTeamId, fixture = true) }
          }
          pastDef.await() to upcomingDef.await()
        }
        val fallbackList = listOfNotNull(hintPastRes.getOrNull(), hintUpcomingRes.getOrNull())
        if (fallbackList.isEmpty() && allFailed) {
          val err = pastAllRes.exceptionOrNull()
            ?: upcomingAllRes.exceptionOrNull()
            ?: hintPastRes.exceptionOrNull()
            ?: IllegalStateException("Network error")
          throw err
        }
        initialResponses + fallbackList
      } else if (needsHintUpcomingOnly &&
        canonicalHintSlug.isNotBlank() &&
        canonicalHintSlug != "all"
      ) {
        val hintUpcomingRes = runNetworkCatching {
          fetchTeamSchedulePayload(league = canonicalHintSlug, teamId = cleanTeamId, fixture = true)
        }
        val extra = listOfNotNull(hintUpcomingRes.getOrNull())
        initialResponses + extra
      } else {
        if (allFailed) {
          throw pastAllRes.exceptionOrNull()
            ?: upcomingAllRes.exceptionOrNull()
            ?: IllegalStateException("Network error")
        }
        initialResponses
      }

      val deduped = LinkedHashMap<String, MatchItem>()
      responses.forEach { payload ->
        val fallbackSlug = canonicalHintSlug.takeIf { it.isNotBlank() && it != "all" } ?: "all"
        payload.data.events.orEmpty().forEach { event ->
          val parsed = parseScheduleEventToMatch(
            event = event,
            fallbackSlug = fallbackSlug,
            fetchedAtMs = payload.fetchedAtMs,
          ) ?: return@forEach
          mergeMatchPreservingLeague(deduped, parsed)
        }
      }

      val allMatches = deduped.values.sortedBy { it.epochMillis }
      allMatches.forEach { mergeMatchIntoConcurrentMap(matchByIdCache, it) }

      val competitions = allMatches
        .groupBy { LeagueCatalog.canonicalSlugOrSelf(it.leagueSlug).ifBlank { it.leagueSlug } }
        .map { (slug, list) ->
          val sample = list.first()
          TeamCompetitionOption(
            slug = slug,
            arabicName = LeagueCatalog.arabicLeagueName(slug, sample.leagueName),
            logoUrl = sample.leagueLogoUrl ?: LeagueCatalog.fallbackLeagueLogoUrl(slug),
            matchCount = list.size,
          )
        }
        .sortedWith(
          compareBy<TeamCompetitionOption> { LeagueCatalog.leaguePriority(it.slug) }
            .thenByDescending { it.matchCount },
        )

      val headerTeam = responses.firstNotNullOfOrNull { it.data.team }
      val resolvedRawName = headerTeam?.displayName
        ?: headerTeam?.name
        ?: teamName.ifBlank { teamArabicName }
      val resolvedArabicName = teamArabicName.takeIf { it.isNotBlank() && it != "فريق مفضل" }
        ?.let { ArabicFootballTranslator.translateTeamName(it, null) }
        ?: LeagueCatalog.arabicTeamName(resolvedRawName, null)
      val resolvedTeamLogo = normalizeImageUrl(teamLogoUrl)
        ?: normalizeImageUrl(headerTeam?.logo)
        ?: pickBestLogo(headerTeam?.logos)
        ?: cleanTeamId.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.let {
          "https://a.espncdn.com/i/teamlogos/soccer/500/$it.png"
        }
      val seasonLabel = responses.firstNotNullOfOrNull {
        it.data.season?.displayName?.takeIf { s -> s.isNotBlank() }
      }
      val recordSummary = headerTeam?.recordSummary?.takeIf { it.isNotBlank() }
      val standingSummary = headerTeam?.standingSummary?.takeIf { it.isNotBlank() }

      val schedule = TeamSeasonSchedule(
        teamId = cleanTeamId,
        teamName = resolvedRawName,
        teamArabicName = resolvedArabicName,
        teamLogoUrl = resolvedTeamLogo,
        seasonDisplayName = seasonLabel,
        recordSummary = recordSummary,
        standingSummary = standingSummary,
        competitions = competitions,
        matches = allMatches,
      )
        if (allMatches.isNotEmpty()) {
          teamSeasonCache[cleanTeamId] = CachedTeamSeason(schedule, clock())
        }
        Result.success(schedule)
      } catch (e: Exception) {
        if (e is CancellationException) throw e
        if (forceRefresh) return@runCoalesced Result.failure(e)
        val cached = getCachedTeamSeason(cleanTeamId)
        if (cached != null) Result.success(cached) else Result.failure(e)
      }
    }
  }

  private fun parseScheduleEventToMatch(
    event: EspnTeamScheduleEventDto,
    fallbackSlug: String,
    fetchedAtMs: Long = 0L,
  ): MatchItem? {
    val competition: EspnTeamScheduleCompetitionDto = event.competitions?.firstOrNull() ?: return null
    val eventId = event.id ?: competition.id ?: return null
    val eventDate = event.date ?: competition.date.orEmpty()

    val seasonSlug = event.season?.slug?.takeIf { it.isNotBlank() }
    val seasonNameCandidate = event.season?.displayName ?: event.season?.name ?: event.season?.abbreviation
    val canonicalSeasonSlug = LeagueCatalog.canonicalSlugFromSeason(
      seasonSlug = seasonSlug,
      seasonDisplayName = seasonNameCandidate,
    )
    val eventLeague = (competition.league ?: event.league)
      ?.takeIf { !isGenericAllLeagueDto(it) }
    val linkHint = extractLeagueHintFromLinks(event.links)
    val espnLeagueId = eventLeague?.id?.takeIf { it.isNotBlank() && it != "0" && it != "46" }
      ?: extractLeagueIdFromUid(event.uid)?.takeIf { it != "0" && it != "46" }
      ?: extractLeagueIdFromUid(competition.uid)?.takeIf { it != "0" && it != "46" }
      ?: linkHint.espnId?.takeIf { it != "0" && it != "46" }
    val linkSlug = linkHint.slug

    val rawEventLeagueName = firstCleanLeagueText(
      eventLeague?.name,
      eventLeague?.shortName,
      eventLeague?.midsizeName,
    )
    val rawDisplayName = firstCleanLeagueText(
      event.season?.displayName,
      event.season?.name,
    )
    val nameMatchedSlug = LeagueCatalog.canonicalSlugFromName(rawEventLeagueName)
      ?: LeagueCatalog.canonicalSlugFromName(rawDisplayName)
      ?: LeagueCatalog.canonicalSlugFromName(eventLeague?.abbreviation)
      ?: LeagueCatalog.canonicalSlugFromName(event.season?.abbreviation)
      ?: linkHint.nameSlug

    val cleanedEventLeague = rawEventLeagueName?.let(ArabicFootballTranslator::cleanLeagueSourceName)
      ?.takeIf { it.isNotBlank() && !LeagueCatalog.isStageSlug(it) && !it.equals("soccer", ignoreCase = true) }
    val cleanedDisplay = rawDisplayName?.let(ArabicFootballTranslator::cleanLeagueSourceName)
      ?.takeIf { it.isNotBlank() && !LeagueCatalog.isStageSlug(it) && !it.equals("soccer", ignoreCase = true) }

    val rawResolvedSlug = eventLeague?.slug?.takeIf {
      it.isNotBlank() && it != "all" && !LeagueCatalog.isStageSlug(it)
    }
      ?: linkSlug?.takeIf { it != "all" }
      ?: espnLeagueId?.let { LeagueCatalog.slugByEspnId(it) }
      ?: canonicalSeasonSlug?.takeIf { it != "all" }
      ?: nameMatchedSlug
      ?: fallbackSlug.takeIf { it != "all" && !LeagueCatalog.isStageSlug(it) }
      ?: seasonSlug?.takeIf { it != "all" && !LeagueCatalog.isStageSlug(it) }
      ?: espnLeagueId?.let { "espn.$it" }
      ?: deriveSlugFromCleanLeagueName(cleanedEventLeague ?: cleanedDisplay)
      ?: fallbackSlug
    val leagueSlug = LeagueCatalog.canonicalSlugOrSelf(rawResolvedSlug).ifBlank { fallbackSlug }

    val leagueNameForLookup = rawEventLeagueName ?: rawDisplayName ?: leagueSlug
    val leagueName = cleanedEventLeague ?: cleanedDisplay ?: leagueSlug
    val leagueArabicName = LeagueCatalog.arabicLeagueName(leagueSlug, leagueNameForLookup)
    val leagueLogo = pickBestLogo(eventLeague?.logos)
      ?: eventLeague?.id?.takeIf { it != "0" && it != "46" }?.let(::buildLeagueCdnLogo)
      ?: espnLeagueId?.let(::buildLeagueCdnLogo)
      ?: LeagueCatalog.fallbackLeagueLogoUrl(leagueSlug)

    val competitors = competition.competitors.orEmpty()
    val homeComp = competitors.firstOrNull { it.homeAway.equals("home", ignoreCase = true) }
      ?: competitors.getOrNull(0)
      ?: return null
    val awayComp = competitors.firstOrNull { it.homeAway.equals("away", ignoreCase = true) }
      ?: competitors.getOrNull(1)
      ?: return null

    val statusType = competition.status?.type
    val statusName = statusType?.name?.uppercase().orEmpty()
    val status = resolveMatchStatus(statusType)

    val epochMillis = parseIsoMillis(eventDate)
    val kickoffFormatted = formatLocalTime(epochMillis)
    val minuteDisplay = resolveMinuteDisplay(
      status = status,
      displayClock = competition.status?.displayClock,
      shortDetail = statusType?.shortDetail,
      statusName = statusName,
      kickoffTime = kickoffFormatted,
    )

    val homeId = homeComp.team?.id ?: homeComp.id ?: "home_$eventId"
    val awayId = awayComp.team?.id ?: awayComp.id ?: "away_$eventId"

    val homeTeam = TeamInfo(
      id = homeId,
      name = homeComp.team?.displayName ?: homeComp.team?.name ?: "Home",
      arabicName = LeagueCatalog.arabicTeamName(
        rawName = homeComp.team?.displayName ?: homeComp.team?.name ?: "Home",
        shortDisplayName = homeComp.team?.shortDisplayName,
      ),
      abbreviation = homeComp.team?.abbreviation ?: "",
      logoUrl = resolveTeamLogo(homeComp.team),
      score = if (status == MatchStatus.UPCOMING ||
        status == MatchStatus.POSTPONED ||
        status == MatchStatus.CANCELED
      ) {
        null
      } else {
        homeComp.score?.intScore
      },
      isWinner = homeComp.winner == true,
      record = homeComp.records?.firstOrNull()?.summary,
    )

    val awayTeam = TeamInfo(
      id = awayId,
      name = awayComp.team?.displayName ?: awayComp.team?.name ?: "Away",
      arabicName = LeagueCatalog.arabicTeamName(
        rawName = awayComp.team?.displayName ?: awayComp.team?.name ?: "Away",
        shortDisplayName = awayComp.team?.shortDisplayName,
      ),
      abbreviation = awayComp.team?.abbreviation ?: "",
      logoUrl = resolveTeamLogo(awayComp.team),
      score = if (status == MatchStatus.UPCOMING ||
        status == MatchStatus.POSTPONED ||
        status == MatchStatus.CANCELED
      ) {
        null
      } else {
        awayComp.score?.intScore
      },
      isWinner = awayComp.winner == true,
      record = awayComp.records?.firstOrNull()?.summary,
    )

    val normalizedFetchedAtMs = fetchedAtMs.takeIf { it > 0L } ?: 0L
    return MatchItem(
      id = eventId,
      leagueSlug = leagueSlug,
      leagueName = leagueName,
      leagueArabicName = leagueArabicName,
      leagueLogoUrl = leagueLogo,
      dateIso = eventDate,
      epochMillis = epochMillis,
      kickoffTimeFormatted = kickoffFormatted,
      status = status,
      statusCode = statusName,
      minuteDisplay = minuteDisplay,
      venueName = ArabicFootballTranslator.translateLocation(competition.venue?.fullName),
      venueCity = ArabicFootballTranslator.translateLocation(competition.venue?.address?.city),
      homeTeam = homeTeam,
      awayTeam = awayTeam,
      keyEvents = emptyList(),
      liveClockSeconds = if (status == MatchStatus.LIVE) competition.status?.clock?.toInt()?.takeIf { it >= 0 } else null,
      clockFetchedAtMs = if (status == MatchStatus.LIVE) normalizedFetchedAtMs else 0L,
      fetchedAtMs = normalizedFetchedAtMs,
    )
  }

  suspend fun getLeagueSeasonMatches(
    leagueSlug: String,
    forceRefresh: Boolean = false,
    onPreliminarySchedule: (suspend (LeagueSeasonSchedule) -> Unit)? = null,
  ): Result<LeagueSeasonSchedule> = withContext(Dispatchers.IO) {
    val effectiveSlug = canonicalLeagueQuerySlug(leagueSlug)
    if (!forceRefresh && isLeagueSeasonFresh(effectiveSlug)) {
      getCachedLeagueSeason(effectiveSlug)?.let { cached ->
        return@withContext Result.success(cached)
      }
    }

    runCoalesced(inFlightLeagueSeasons, effectiveSlug, forceRefresh = forceRefresh) {
      try {
        triggerLazyCompetitionLogoSyncIfNeeded()
      val baseAttempt = runNetworkCatching {
        withTimeoutOrNull(5_000L) {
          fetchLeagueScoreboardPayload(
            league = effectiveSlug,
            dates = null,
            limit = 100,
          )
        } ?: throw java.net.SocketTimeoutException("League scoreboard timeout")
      }
      val basePayload = baseAttempt.getOrNull()
      val baseValue = basePayload?.data
      val baseLeague = baseValue?.leagues?.firstOrNull()
      val baseErr = baseAttempt.exceptionOrNull()
      val isBaseClientError = baseErr is HttpException && (baseErr.code() == 400 || baseErr.code() == 404)
      val lightweightAttempt = if (!isBaseClientError && (baseAttempt.isFailure ||
        (baseValue?.events.isNullOrEmpty() && baseLeague?.calendar.isNullOrEmpty())
      )) {
        runNetworkCatching {
          withTimeoutOrNull(5_000L) {
            fetchLeagueScoreboardPayload(
              league = effectiveSlug,
              dates = null,
              limit = null,
            )
          } ?: throw java.net.SocketTimeoutException("League scoreboard timeout")
        }
      } else {
        null
      }

      val primaryResponse = baseValue ?: lightweightAttempt?.getOrNull()?.data
      val baseResponses = listOfNotNull(basePayload, lightweightAttempt?.getOrNull())
      val leagueDto = primaryResponse?.leagues?.firstOrNull()
        ?: lightweightAttempt?.getOrNull()?.data?.leagues?.firstOrNull()

      pickBestLogo(leagueDto?.logos)?.let { rememberLearnedLeagueLogo(effectiveSlug, it) }

      val calendarEntries = leagueDto?.calendar.orEmpty()
      val calendarMillis = calendarEntries.mapNotNull { entry ->
        parseIsoMillis(entry).takeIf { it > 0L }
      }
      val maxCalendarMillis = calendarMillis.maxOrNull() ?: 0L
      val rawSeasonStart = parseIsoMillis(leagueDto?.season?.startDate.orEmpty())
      val rawCalendarStart = parseIsoMillis(leagueDto?.calendarStartDate.orEmpty())
      val rawSeasonEnd = parseIsoMillis(leagueDto?.season?.endDate.orEmpty())
      val rawCalendarEnd = parseIsoMillis(leagueDto?.calendarEndDate.orEmpty())
      val seasonStartMillis = listOf(rawSeasonStart, rawCalendarStart).filter { it > 0L }.minOrNull() ?: 0L
      val seasonEndMillis = listOf(rawSeasonEnd, rawCalendarEnd, maxCalendarMillis).filter { it > 0L }.maxOrNull() ?: 0L

      val prelimName = LeagueCatalog.arabicLeagueName(
        effectiveSlug,
        leagueDto?.name ?: effectiveSlug,
      )
      val rawLeagueDtoLogo = pickBestLogo(leagueDto?.logos)
        ?: leagueDto?.id?.takeIf { it != "0" && it != "46" }?.let(::buildLeagueCdnLogo)
      val rawSeasonLabel = leagueDto?.season?.displayName?.takeIf { it.isNotBlank() }
        ?: leagueDto?.season?.year?.let { "$it" }
      val prelimSeasonLabel = formatArabicSeasonLabel(rawSeasonLabel, effectiveSlug)

      val baseParsedMatches = baseResponses
        .flatMap { payload ->
          parseScoreboard(
            response = payload.data,
            fallbackSlug = effectiveSlug,
            fetchedAtMs = payload.fetchedAtMs,
          )
        }
        .distinctBy { it.id }
        .sortedBy { it.epochMillis }
      if (baseParsedMatches.isNotEmpty() && onPreliminarySchedule != null) {
        baseParsedMatches.forEach { mergeMatchIntoConcurrentMap(matchByIdCache, it) }
        onPreliminarySchedule(
          LeagueSeasonSchedule(
            leagueSlug = effectiveSlug,
            leagueArabicName = LeagueCatalog.arabicLeagueName(
              effectiveSlug,
              leagueDto?.name ?: baseParsedMatches.firstOrNull()?.leagueName ?: effectiveSlug,
            ),
            leagueLogoUrl = rawLeagueDtoLogo
              ?: baseParsedMatches.firstNotNullOfOrNull { it.leagueLogoUrl }
              ?: LeagueCatalog.fallbackLeagueLogoUrl(effectiveSlug),
            seasonDisplayName = prelimSeasonLabel,
            matches = baseParsedMatches,
          ),
        )
      }

      val calendarMonthKeys = extractSeasonMonthKeys(
        calendarEntries = calendarEntries,
        seasonStartMillis = seasonStartMillis,
        seasonEndMillis = seasonEndMillis,
      )
      val monthKeys = calendarMonthKeys.ifEmpty { buildFallbackSurroundingMonths() }

      val monthSemaphore = Semaphore(14)
      // Pass 1: Query compact YYYYMM months first (supported across ESPN leagues and cups),
      // falling back to YYYYMMDD-YYYYMMDD date ranges for any month where YYYYMM fails.
      val rangePairs = if (monthKeys.isNotEmpty()) {
        coroutineScope {
          monthKeys.map { monthKey ->
            async {
              monthSemaphore.withPermit {
                val compactTry = fetchMonthScoreboard(effectiveSlug, monthKey, forceRefresh)
                val usedRangeFallback = compactTry.isFailure
                val result = if (compactTry.isSuccess) {
                  compactTry
                } else {
                  fetchMonthScoreboard(effectiveSlug, monthKeyToDateRange(monthKey), forceRefresh)
                }
                Triple(monthKey, result, usedRangeFallback)
              }
            }
          }.awaitAll()
        }
      } else {
        emptyList()
      }
      val rangeResults = rangePairs.map { it.second }

      val deduped = LinkedHashMap<String, MatchItem>()
      baseResponses.forEach { payload ->
        parseScoreboard(
          response = payload.data,
          fallbackSlug = effectiveSlug,
          fetchedAtMs = payload.fetchedAtMs,
        ).forEach { match ->
          mergeMatchPreservingLeague(deduped, match)
        }
      }
      var rangeMatchCount = 0
      rangeResults.forEach { res ->
        res.getOrNull()?.let { payload ->
          val parsed = parseScoreboard(
            response = payload.data,
            fallbackSlug = effectiveSlug,
            fetchedAtMs = payload.fetchedAtMs,
          )
          rangeMatchCount += parsed.size
          parsed.forEach { match ->
            mergeMatchPreservingLeague(deduped, match)
          }
        }
      }

      // Secondary month fallback: if all YYYYMM calls returned 200 OK with 0 events,
      // try YYYYMMDD-YYYYMMDD for any months that didn't already use the range fallback.
      val rangeFallbackResults = if (rangeMatchCount == 0 && monthKeys.isNotEmpty()) {
        val pendingRangeKeys = rangePairs
          .filter { (_, res, alreadyTriedRange) ->
            !alreadyTriedRange && res.getOrNull()?.data?.events.isNullOrEmpty()
          }
          .map { it.first }
        if (pendingRangeKeys.isNotEmpty()) {
          coroutineScope {
            pendingRangeKeys.map { monthKey ->
              async {
                monthSemaphore.withPermit {
                  fetchMonthScoreboard(effectiveSlug, monthKeyToDateRange(monthKey), forceRefresh)
                }
              }
            }.awaitAll()
          }
        } else {
          emptyList()
        }
      } else {
        emptyList()
      }
      rangeFallbackResults.forEach { res ->
        res.getOrNull()?.let { payload ->
          val parsed = parseScoreboard(
            response = payload.data,
            fallbackSlug = effectiveSlug,
            fetchedAtMs = payload.fetchedAtMs,
          )
          rangeMatchCount += parsed.size
          parsed.forEach { match ->
            mergeMatchPreservingLeague(deduped, match)
          }
        }
      }

      var hasUpcomingMatches = deduped.values.any {
        it.status == MatchStatus.UPCOMING || it.status == MatchStatus.POSTPONED
      }

      val needsFollowUpPasses = deduped.isEmpty() || rangeMatchCount == 0 || !hasUpcomingMatches
      if (needsFollowUpPasses && onPreliminarySchedule != null && deduped.size > baseParsedMatches.size) {
        val prelimSeasonMatches = deduped.values.sortedBy { it.epochMillis }
        prelimSeasonMatches.forEach { mergeMatchIntoConcurrentMap(matchByIdCache, it) }
        onPreliminarySchedule(
          LeagueSeasonSchedule(
            leagueSlug = effectiveSlug,
            leagueArabicName = LeagueCatalog.arabicLeagueName(
              effectiveSlug,
              leagueDto?.name ?: prelimSeasonMatches.firstOrNull()?.leagueName ?: prelimName,
            ),
            leagueLogoUrl = rawLeagueDtoLogo
              ?: prelimSeasonMatches.firstNotNullOfOrNull { it.leagueLogoUrl }
              ?: LeagueCatalog.fallbackLeagueLogoUrl(effectiveSlug),
            seasonDisplayName = prelimSeasonLabel,
            matches = prelimSeasonMatches,
          ),
        )
      }

      // Pass 2a: If still empty, monthly calls returned 0 matches, OR no upcoming matches found
      // while ESPN gave specific calendar matchday dates, fetch prioritized matchdays directly.
      val dayResults = if (needsFollowUpPasses) {
        val dayKeys = extractPrioritizedCalendarDays(
          calendarEntries = calendarEntries,
          limit = 20,
          futureOnly = rangeMatchCount > 0 && deduped.isNotEmpty(),
        )
        if (dayKeys.isNotEmpty()) {
          coroutineScope {
            dayKeys.map { dayKey ->
              async {
                monthSemaphore.withPermit {
                  runNetworkCatching {
                    withTimeoutOrNull(5_000L) {
                      fetchLeagueScoreboardPayload(
                        league = effectiveSlug,
                        dates = dayKey,
                        limit = null,
                      )
                    } ?: throw java.net.SocketTimeoutException("Day timeout")
                  }
                }
              }
            }.awaitAll()
          }
        } else {
          emptyList()
        }
      } else {
        emptyList()
      }
      dayResults.forEach { res ->
        res.getOrNull()?.let { payload ->
          parseScoreboard(
            response = payload.data,
            fallbackSlug = effectiveSlug,
            fetchedAtMs = payload.fetchedAtMs,
          ).forEach { match ->
            mergeMatchPreservingLeague(deduped, match)
          }
        }
      }

      hasUpcomingMatches = deduped.values.any {
        it.status == MatchStatus.UPCOMING || it.status == MatchStatus.POSTPONED
      }

      val anyMonthSucceeded = rangeResults.any { it.isSuccess } ||
        rangeFallbackResults.any { it.isSuccess } ||
        dayResults.any { it.isSuccess }
      val anyBaseSucceeded = baseAttempt.isSuccess || lightweightAttempt?.isSuccess == true
      val allRequestsFailed = !anyBaseSucceeded && !anyMonthSucceeded

      // Pass 3: If upcoming fixtures are still missing (e.g. seasonEndDate truncated to today),
      // fetch the next few upcoming months via YYYYMM, and if still missing try date-window ranges.
      if (!hasUpcomingMatches && !allRequestsFailed) {
        val extraMonthKeys = buildExtraUpcomingMonthKeys(alreadyQueried = monthKeys)
        if (extraMonthKeys.isNotEmpty()) {
          val extraResults = coroutineScope {
            extraMonthKeys.map { monthKey ->
              async {
                monthSemaphore.withPermit {
                  fetchMonthScoreboard(effectiveSlug, monthKey, forceRefresh)
                }
              }
            }.awaitAll()
          }
          extraResults.forEach { res ->
            res.getOrNull()?.let { payload ->
              parseScoreboard(
                response = payload.data,
                fallbackSlug = effectiveSlug,
                fetchedAtMs = payload.fetchedAtMs,
              ).forEach { match ->
                mergeMatchPreservingLeague(deduped, match)
              }
            }
          }
          hasUpcomingMatches = deduped.values.any {
            it.status == MatchStatus.UPCOMING || it.status == MatchStatus.POSTPONED
          }
        }
      }

      if (!hasUpcomingMatches && !allRequestsFailed) {
        val upcomingRanges = buildUpcomingWindowRanges()
        val windowResults = coroutineScope {
          upcomingRanges.map { rangeStr ->
            async {
              monthSemaphore.withPermit {
                runNetworkCatching {
                  withTimeoutOrNull(5_000L) {
                    fetchLeagueScoreboardPayload(
                      league = effectiveSlug,
                      dates = rangeStr,
                      limit = 200,
                    )
                  } ?: throw java.net.SocketTimeoutException("Upcoming window timeout")
                }
              }
            }
          }.awaitAll()
        }
        windowResults.forEach { res ->
          res.getOrNull()?.let { payload ->
            parseScoreboard(
              response = payload.data,
              fallbackSlug = effectiveSlug,
              fetchedAtMs = payload.fetchedAtMs,
            ).forEach { match ->
              mergeMatchPreservingLeague(deduped, match)
            }
          }
        }
      }

      // Supplement with any already-fetched daily/cached matches belonging to this competition
      if (deduped.isEmpty() && !forceRefresh) {
        matchByIdCache.values.forEach { cachedMatch ->
          if (LeagueCatalog.canonicalSlugOrSelf(cachedMatch.leagueSlug) == effectiveSlug) {
            deduped[cachedMatch.id] = cachedMatch
          }
        }
      }

      if (allRequestsFailed && deduped.isEmpty()) {
        val err = baseAttempt.exceptionOrNull()
          ?: lightweightAttempt?.exceptionOrNull()
          ?: rangeResults.firstOrNull { it.isFailure }?.exceptionOrNull()
          ?: rangeFallbackResults.firstOrNull { it.isFailure }?.exceptionOrNull()
          ?: IllegalStateException("Network error")
        val isUnavailableSlugHttp = err is HttpException && (err.code() == 400 || err.code() == 404)
        if (!isUnavailableSlugHttp) {
          throw err
        }
      }

      val seasonToleranceMs = 3L * 86_400_000L
      val hasExplicitSeasonEnd = rawSeasonEnd > seasonStartMillis
      val upperBoundMillis = if (hasExplicitSeasonEnd) {
        maxOf(rawSeasonEnd, seasonEndMillis) + seasonToleranceMs
      } else {
        Long.MAX_VALUE
      }
      val filteredMatches = deduped.values
        .filter { match ->
          if (seasonStartMillis > 0L && match.epochMillis > 0L) {
            val afterStart = match.epochMillis >= (seasonStartMillis - seasonToleranceMs)
            val beforeEnd = match.status == MatchStatus.UPCOMING ||
              match.status == MatchStatus.POSTPONED ||
              match.epochMillis <= upperBoundMillis
            afterStart && beforeEnd
          } else {
            true
          }
        }
        .sortedBy { it.epochMillis }

      filteredMatches.forEach { mergeMatchIntoConcurrentMap(matchByIdCache, it) }

      val resolvedName = LeagueCatalog.arabicLeagueName(
        effectiveSlug,
        leagueDto?.name ?: filteredMatches.firstOrNull()?.leagueName ?: effectiveSlug,
      )
      val resolvedLogo = rawLeagueDtoLogo
        ?: filteredMatches.firstNotNullOfOrNull { it.leagueLogoUrl }
        ?: LeagueCatalog.fallbackLeagueLogoUrl(effectiveSlug)

      val schedule = LeagueSeasonSchedule(
        leagueSlug = effectiveSlug,
        leagueArabicName = resolvedName,
        leagueLogoUrl = resolvedLogo,
        seasonDisplayName = prelimSeasonLabel,
        matches = filteredMatches,
      )
        if (filteredMatches.isNotEmpty()) {
          leagueSeasonCache[effectiveSlug] = CachedLeagueSeason(schedule, clock())
        }
        Result.success(schedule)
      } catch (e: Exception) {
        if (e is CancellationException) throw e
        if (forceRefresh) return@runCoalesced Result.failure(e)
        val cached = getCachedLeagueSeason(effectiveSlug)
        if (cached != null) Result.success(cached) else Result.failure(e)
      }
    }
  }

  private suspend fun fetchMonthScoreboard(
    leagueSlug: String,
    datesParam: String,
    forceRefresh: Boolean = false,
  ): Result<FetchedPayload<EspnScoreboardResponse>> {
    val cacheKey = "$leagueSlug|m:$datesParam"
    val now = clock()
    if (!forceRefresh) {
      rawScoreboardCache[cacheKey]?.let { cached ->
        if ((now - cached.cachedAtMs) in 0L until 60_000L) {
          return Result.success(
            FetchedPayload(
              data = cached.response,
              fetchedAtMs = cached.dataFetchedAtMs,
              source = FetchSource.REPO_CACHE,
            ),
          )
        }
      }
    }
    return runCoalesced(inFlightScoreboards, cacheKey, forceRefresh = forceRefresh) {
      val firstTry = runNetworkCatching {
        withTimeoutOrNull(5_000L) {
          fetchLeagueScoreboardPayload(
            league = leagueSlug,
            dates = datesParam,
            limit = 200,
          )
        } ?: throw java.net.SocketTimeoutException("Month timeout")
      }
      if (firstTry.isSuccess) {
        firstTry.getOrNull()?.let { payload ->
          updateRawScoreboardCacheIfFresher(cacheKey, payload)
        }
        return@runCoalesced firstTry
      }
      val firstErr = firstTry.exceptionOrNull()
      if (firstErr is HttpException && (firstErr.code() == 400 || firstErr.code() == 404)) {
        return@runCoalesced firstTry
      }
      val secondTry = runNetworkCatching {
        withTimeoutOrNull(5_000L) {
          fetchLeagueScoreboardPayload(
            league = leagueSlug,
            dates = datesParam,
            limit = null,
          )
        } ?: throw java.net.SocketTimeoutException("Month retry timeout")
      }
      secondTry.getOrNull()?.let { payload ->
        updateRawScoreboardCacheIfFresher(cacheKey, payload)
      }
      secondTry
    }
  }

  private fun monthKeyToDateRange(monthKey: String): String {
    if (monthKey.length != 6) return monthKey
    val year = monthKey.substring(0, 4).toIntOrNull() ?: return monthKey
    val month = monthKey.substring(4, 6).toIntOrNull() ?: return monthKey
    val cal = Calendar.getInstance(UTC_TZ).apply {
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
      set(Calendar.DAY_OF_MONTH, 1)
    }
    val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    return String.format(Locale.US, "%04d%02d01-%04d%02d%02d", year, month, year, month, maxDay)
  }

  private fun buildExtraUpcomingMonthKeys(alreadyQueried: List<String>): List<String> {
    val queriedSet = alreadyQueried.toSet()
    val cal = Calendar.getInstance(MatchDay.MAKKAH_TIMEZONE).apply {
      set(Calendar.DAY_OF_MONTH, 1)
    }
    val extras = mutableListOf<String>()
    repeat(5) {
      val key = String.format(
        Locale.US,
        "%04d%02d",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
      )
      if (key !in queriedSet) {
        extras += key
      }
      cal.add(Calendar.MONTH, 1)
    }
    return extras
  }

  private fun buildUpcomingWindowRanges(): List<String> {
    val today = MatchDay.today()
    val start1 = today.toApiDateParam()
    val end1 = today.plusDays(60).toApiDateParam()
    val start2 = today.plusDays(61).toApiDateParam()
    val end2 = today.plusDays(120).toApiDateParam()
    return listOf("$start1-$end1", "$start2-$end2")
  }

  private fun extractPrioritizedCalendarDays(
    calendarEntries: List<String>,
    limit: Int,
    futureOnly: Boolean = false,
  ): List<String> {
    if (calendarEntries.isEmpty()) return emptyList()
    val now = clock()
    val startOfTodayMs = now - 12L * 3_600_000L
    val parsed = calendarEntries
      .mapNotNull { entry ->
        val m = SEASON_DAY_REGEX.find(entry) ?: return@mapNotNull null
        val key = "${m.groupValues[1]}${m.groupValues[2]}${m.groupValues[3]}"
        val ts = parseIsoMillis(entry)
        key to ts
      }
      .distinctBy { it.first }

    val futureDays = parsed
      .filter { (_, ts) -> ts == 0L || ts >= startOfTodayMs }
      .sortedBy { (_, ts) -> if (ts == 0L) Long.MAX_VALUE else ts }
      .map { it.first }

    if (futureOnly) {
      return futureDays.take(limit)
    }

    val pastDays = parsed
      .filter { (_, ts) -> ts in 1L until startOfTodayMs }
      .sortedByDescending { (_, ts) -> ts }
      .map { it.first }

    val futureQuota = minOf(futureDays.size, (limit * 3) / 4)
    val selected = LinkedHashSet<String>()
    selected.addAll(futureDays.take(futureQuota.coerceAtLeast(1)))
    if (selected.size < limit) {
      selected.addAll(pastDays.take(limit - selected.size))
    }
    if (selected.size < limit) {
      selected.addAll(futureDays)
    }
    return selected.take(limit)
  }

  private fun extractSeasonMonthKeys(
    calendarEntries: List<String>,
    seasonStartMillis: Long,
    seasonEndMillis: Long,
  ): List<String> {
    val months = LinkedHashSet<String>()
    calendarEntries.forEach { entry ->
      val m = SEASON_MONTH_REGEX.find(entry) ?: return@forEach
      months += "${m.groupValues[1]}${m.groupValues[2]}"
    }
    if (seasonStartMillis > 0L) {
      val now = clock()
      val effectiveEnd = if (seasonEndMillis > seasonStartMillis) {
        seasonEndMillis
      } else {
        now + 150L * 86_400_000L
      }
      val cal = Calendar.getInstance(UTC_TZ).apply {
        timeInMillis = seasonStartMillis
        set(Calendar.DAY_OF_MONTH, 1)
      }
      val endCal = Calendar.getInstance(UTC_TZ).apply {
        timeInMillis = effectiveEnd
      }
      var guard = 0
      while (guard < 18 &&
        (cal.get(Calendar.YEAR) < endCal.get(Calendar.YEAR) ||
          (cal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR) &&
            cal.get(Calendar.MONTH) <= endCal.get(Calendar.MONTH)))
      ) {
        months += String.format(
          Locale.US,
          "%04d%02d",
          cal.get(Calendar.YEAR),
          cal.get(Calendar.MONTH) + 1,
        )
        cal.add(Calendar.MONTH, 1)
        guard++
      }
    }
    return months.toList().sorted()
  }

  private fun buildFallbackSurroundingMonths(): List<String> {
    val cal = Calendar.getInstance(MatchDay.MAKKAH_TIMEZONE).apply {
      set(Calendar.DAY_OF_MONTH, 1)
      add(Calendar.MONTH, -3)
    }
    return List(9) {
      val key = String.format(
        Locale.US,
        "%04d%02d",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
      )
      cal.add(Calendar.MONTH, 1)
      key
    }
  }

  suspend fun getMatchDetail(
    leagueSlug: String,
    eventId: String,
    forceRefresh: Boolean = false,
  ): Result<MatchDetailData> = withContext(Dispatchers.IO) {
    if (!forceRefresh) {
      val cachedEntry = matchDetailCache[eventId]
      if (cachedEntry != null) {
        val ttl = recommendedDetailTtlMs(cachedEntry.data)
        if (isMatchDetailFresh(eventId, ttlMs = ttl)) {
          return@withContext Result.success(cachedEntry.data)
        }
      }
    }
    runCoalesced(inFlightMatchDetails, eventId, forceRefresh = forceRefresh) {
      try {
        val cachedBaseMatch = matchByIdCache[eventId]
        val candidateInputSlug = LeagueCatalog.canonicalSlugOrSelf(leagueSlug)
        val effectiveSlug = when {
          candidateInputSlug.isNotBlank() && !LeagueCatalog.isStageSlug(candidateInputSlug) -> candidateInputSlug
          cachedBaseMatch?.leagueSlug?.let { !LeagueCatalog.isStageSlug(it) && it.isNotBlank() } == true ->
            cachedBaseMatch.leagueSlug
          else -> "all"
        }
      val (summaryPayload, preFetched365Game) = coroutineScope {
        val summaryDeferred = async {
          fetchMatchSummaryPayload(league = effectiveSlug, eventId = eventId)
        }
        val s365Deferred = if (cachedBaseMatch != null && scores365Api != null) {
          async { fetchScores365MatchDetailSafe(cachedBaseMatch) }
        } else {
          null
        }
        summaryDeferred.await() to s365Deferred?.await()
      }
      val summary = summaryPayload.data

      val headerCompetition = summary.header?.competitions?.firstOrNull()
      val headerLeague = summary.header?.league
      val updatedMatch = if (headerCompetition != null) {
        val rawHeaderLeagueName = headerLeague?.name?.takeIf { it.isNotBlank() && !LeagueCatalog.isStageSlug(it) }
        val headerSlug = headerLeague?.slug?.takeIf { it.isNotBlank() && !LeagueCatalog.isStageSlug(it) }
          ?: headerLeague?.id?.let { LeagueCatalog.slugByEspnId(it) }
          ?: extractLeagueIdFromUid(headerCompetition.uid)?.let { LeagueCatalog.slugByEspnId(it) }
          ?: LeagueCatalog.canonicalSlugFromName(rawHeaderLeagueName)
        val resolvedSlug = (headerSlug ?: cachedBaseMatch?.leagueSlug?.takeIf { !LeagueCatalog.isStageSlug(it) && it != "all" } ?: effectiveSlug)
          .let { LeagueCatalog.canonicalSlugOrSelf(it).ifBlank { it } }
        val lookupLeagueName = rawHeaderLeagueName
          ?: cachedBaseMatch?.leagueName
          ?: resolvedSlug
        val resolvedName = rawHeaderLeagueName?.let(ArabicFootballTranslator::cleanLeagueSourceName)
          ?.takeIf { it.isNotBlank() && !LeagueCatalog.isStageSlug(it) }
          ?: cachedBaseMatch?.leagueName
          ?: resolvedSlug
        val resolvedLogo = pickBestLogo(headerLeague?.logos)
          ?.also { rememberLearnedLeagueLogo(resolvedSlug, it) }
          ?: cachedBaseMatch?.leagueLogoUrl
          ?: headerLeague?.id?.takeIf { it != "0" && it != "46" }?.let { buildLeagueCdnLogo(it) }
          ?: LeagueCatalog.fallbackLeagueLogoUrl(resolvedSlug)
        parseCompetitionToMatch(
          eventId = eventId,
          eventDate = headerCompetition.date ?: cachedBaseMatch?.dateIso.orEmpty(),
          competition = headerCompetition,
          leagueSlug = resolvedSlug,
          leagueName = resolvedName,
          leagueLogoUrl = resolvedLogo,
          leagueLookupName = lookupLeagueName,
          fetchedAtMs = summaryPayload.fetchedAtMs,
        ) ?: cachedBaseMatch
      } else {
        cachedBaseMatch
      } ?: return@runCoalesced Result.failure(IllegalStateException("Match not found"))

      val s365Game = preFetched365Game
        ?: if (scores365Api != null &&
          (cachedBaseMatch == null || updatedMatch.homeTeam.id != cachedBaseMatch.homeTeam.id)
        ) {
          fetchScores365MatchDetailSafe(updatedMatch)
        } else {
          null
        }

      val homeId = updatedMatch.homeTeam.id
      val awayId = updatedMatch.awayTeam.id
      val stats = parseStats(
        teams = summary.boxscore?.teams,
        homeTeamId = homeId,
        headerCompetition = headerCompetition,
      )
      val events = parseKeyEvents(summary.keyEvents, homeId)
        .ifEmpty { updatedMatch.keyEvents }
        .let(::sortEventsDescending)

      val homeRoster = summary.rosters?.firstOrNull {
        it.homeAway.equals("home", ignoreCase = true) || it.team?.id == homeId
      }
      val awayRoster = summary.rosters?.firstOrNull {
        it.homeAway.equals("away", ignoreCase = true) ||
          (it.team?.id != null && it.team.id != homeId)
      }

      val attendanceFormatted = summary.gameInfo?.attendance?.takeIf { it > 0 }?.let {
        String.format(Locale.US, "%,d", it)
      }

      val homeRecent = parseRecentGames(summary.lastFiveGames, homeId)
      val awayRecent = parseRecentGames(summary.lastFiveGames, awayId)
      val homeForm = headerCompetition?.competitors
        ?.firstOrNull { it.homeAway.equals("home", true) || it.team?.id == homeId }
        ?.form?.takeIf { it.isNotBlank() }
        ?: homeRecent.joinToString("") { it.resultCode }.takeIf { it.isNotBlank() }
      val awayForm = headerCompetition?.competitors
        ?.firstOrNull { it.homeAway.equals("away", true) || it.team?.id == awayId }
        ?.form?.takeIf { it.isNotBlank() }
        ?: awayRecent.joinToString("") { it.resultCode }.takeIf { it.isNotBlank() }

      val preserveLiveClockSeed = updatedMatch.fetchedAtMs > 0L &&
        updatedMatch.status == MatchStatus.LIVE &&
        cachedBaseMatch?.status == MatchStatus.LIVE &&
        cachedBaseMatch.minuteDisplay == updatedMatch.minuteDisplay &&
        cachedBaseMatch.clockFetchedAtMs > 0L
      val enrichedMatch = updatedMatch.copy(
        venueName = ArabicFootballTranslator.translateLocation(summary.gameInfo?.venue?.fullName)
          ?: updatedMatch.venueName,
        venueCity = ArabicFootballTranslator.translateLocation(summary.gameInfo?.venue?.address?.city)
          ?: updatedMatch.venueCity,
        liveClockSeconds = if (preserveLiveClockSeed) cachedBaseMatch.liveClockSeconds else updatedMatch.liveClockSeconds,
        clockFetchedAtMs = if (preserveLiveClockSeed) cachedBaseMatch.clockFetchedAtMs else updatedMatch.clockFetchedAtMs,
      )
      var matchForDetail = enrichedMatch
      matchByIdCache.compute(eventId) { _, existing ->
        if (existing == null) {
          enrichedMatch
        } else {
          val existingTs = effectiveFetchedAtMs(existing)
          val incomingTs = effectiveFetchedAtMs(enrichedMatch)
          when {
            existingTs > 0L && incomingTs <= 0L -> {
              val existingSpecific = !isGenericLeagueSlug(existing.leagueSlug)
              val incomingSpecific = !isGenericLeagueSlug(enrichedMatch.leagueSlug)
              matchForDetail = enrichedMatch.copy(
                leagueSlug = if (existingSpecific && !incomingSpecific) existing.leagueSlug else enrichedMatch.leagueSlug,
                leagueName = if (existingSpecific && !incomingSpecific) existing.leagueName else enrichedMatch.leagueName,
                leagueArabicName = if (existingSpecific && !incomingSpecific) existing.leagueArabicName else enrichedMatch.leagueArabicName,
                leagueLogoUrl = enrichedMatch.leagueLogoUrl?.takeIf { it.isNotBlank() } ?: existing.leagueLogoUrl,
                fetchedAtMs = 0L,
                clockFetchedAtMs = 0L,
              )
              existing
            }
            existingTs > 0L || incomingTs > 0L -> {
              val merged = mergeMatchItem(existing = existing, incoming = enrichedMatch)
              matchForDetail = merged
              merged
            }
            else -> {
              val existingSpecific = !isGenericLeagueSlug(existing.leagueSlug)
              val incomingSpecific = !isGenericLeagueSlug(enrichedMatch.leagueSlug)
              val updated = if (existingSpecific && !incomingSpecific) {
                enrichedMatch.copy(
                  leagueSlug = existing.leagueSlug,
                  leagueName = existing.leagueName,
                  leagueArabicName = existing.leagueArabicName,
                  leagueLogoUrl = existing.leagueLogoUrl?.takeIf { it.isNotBlank() } ?: enrichedMatch.leagueLogoUrl,
                )
              } else {
                enrichedMatch
              }
              matchForDetail = updated
              updated
            }
          }
        }
      }
      val mergedMatch = matchForDetail

      val s365RootById = s365Game?.members.orEmpty()
        .mapNotNull { m -> m.id?.let { it to m } }
        .toMap()
      val s365HomeComp = s365Game?.homeCompetitor
      val s365AwayComp = s365Game?.awayCompetitor

      val homeAbsent = mergeAbsentPlayers(
        espnAbsents = parseAbsentPlayers(
          summary = summary,
          teamId = homeId,
          rosterDto = homeRoster,
          teamEvents = events.filter { it.isHomeTeam },
        ),
        s365Absents = parseScores365AbsentPlayers(s365HomeComp, s365RootById),
      )
      val awayAbsent = mergeAbsentPlayers(
        espnAbsents = parseAbsentPlayers(
          summary = summary,
          teamId = awayId,
          rosterDto = awayRoster,
          teamEvents = events.filter { !it.isHomeTeam },
        ),
        s365Absents = parseScores365AbsentPlayers(s365AwayComp, s365RootById),
      )

      val homeLineupSources = parseRosterPlayerSources(homeRoster)
      val awayLineupSources = parseRosterPlayerSources(awayRoster)

      val homeLineup = enrichLineupSourcesWith365Scores(
        espnSources = homeLineupSources,
        s365Comp = s365HomeComp,
        s365RootById = s365RootById,
        expectedEspnTeamId = homeId,
      )
      val awayLineup = enrichLineupSourcesWith365Scores(
        espnSources = awayLineupSources,
        s365Comp = s365AwayComp,
        s365RootById = s365RootById,
        expectedEspnTeamId = awayId,
      )

      val lineupStatus = resolveLineupStatus(
        matchStatus = enrichedMatch.status,
        matchEpochMillis = enrichedMatch.epochMillis,
        homeRoster = homeRoster,
        awayRoster = awayRoster,
        s365HomeComp = s365HomeComp,
        s365AwayComp = s365AwayComp,
        homeLineup = homeLineup,
        awayLineup = awayLineup,
      )

      val detailData = MatchDetailData(
        match = mergedMatch,
        stats = stats,
        events = events,
        homeLineup = homeLineup,
        awayLineup = awayLineup,
        formationHome = homeRoster?.formation ?: s365HomeComp?.lineups?.formation,
        formationAway = awayRoster?.formation ?: s365AwayComp?.lineups?.formation,
        attendance = attendanceFormatted,
        roundLabel = resolveRoundLabel(summary, headerCompetition),
        refereeName = resolveRefereeName(summary.gameInfo, headerCompetition),
        commentatorName = resolveCommentatorName(summary.gameInfo),
        broadcasters = resolveBroadcasters(summary, headerCompetition),
        homeFormString = homeForm,
        awayFormString = awayForm,
        homeRecentGames = homeRecent,
        awayRecentGames = awayRecent,
        homeAbsent = homeAbsent,
        awayAbsent = awayAbsent,
        lineupStatus = lineupStatus,
      )
        val detailWriteNow = clock()
        var returnUnknownWithoutCaching = false
        val persistedDetail = matchDetailCache.compute(eventId) { _, existing ->
          returnUnknownWithoutCaching = false
          if (existing == null) {
            CachedMatchDetail(data = detailData, cachedAtMs = detailWriteNow)
          } else {
            val existingTs = effectiveFetchedAtMs(existing.data.match)
            val incomingTs = effectiveFetchedAtMs(detailData.match)
            when {
              existingTs > 0L && incomingTs <= 0L -> {
                returnUnknownWithoutCaching = true
                existing
              }
              resolveMatchFreshness(existing.data.match, detailData.match) == FreshnessDecision.EXISTING_FRESHER -> {
                existing
              }
              else -> {
                CachedMatchDetail(
                  data = detailData,
                  cachedAtMs = maxOf(existing.cachedAtMs, detailWriteNow),
                )
              }
            }
          }
        }!!.data
        Result.success(if (returnUnknownWithoutCaching) detailData else persistedDetail)
      } catch (e: Exception) {
        if (e is CancellationException) throw e
        if (forceRefresh) {
          return@runCoalesced Result.failure(e)
        }
        val cachedDetail = getCachedMatchDetail(eventId)
        if (cachedDetail != null) {
          return@runCoalesced Result.success(cachedDetail)
        }
        Result.failure(e)
      }
    }
  }

  private fun parseScoreboard(
    response: EspnScoreboardResponse,
    fallbackSlug: String,
    fetchedAtMs: Long = 0L,
  ): List<MatchItem> {
    val leaguesList = response.leagues.orEmpty()
    val validLeaguesList = leaguesList.filter { !isGenericAllLeagueDto(it) }
    val leaguesBySlug = validLeaguesList.mapNotNull { l -> l.slug?.let { it to l } }.toMap()
    val leaguesById = validLeaguesList.mapNotNull { l -> l.id?.let { it to l } }.toMap()
    val topLeague: EspnLeagueDto? = validLeaguesList.firstOrNull() ?: leaguesList.firstOrNull()
    val events = response.events.orEmpty()
    return events.mapNotNull { event ->
      val competition = event.competitions?.firstOrNull() ?: return@mapNotNull null
      val compLeague = (competition.league ?: event.league)
        ?.takeIf { !isGenericAllLeagueDto(it) }
      val linkHint = extractLeagueHintFromLinks(event.links)
      val espnLeagueId = compLeague?.id?.takeIf { it.isNotBlank() && it != "0" && it != "46" }
        ?: extractLeagueIdFromUid(event.uid)?.takeIf { it != "0" && it != "46" }
        ?: extractLeagueIdFromUid(competition.uid)?.takeIf { it != "0" && it != "46" }
        ?: linkHint.espnId?.takeIf { it != "0" && it != "46" }
      val linkSlug = linkHint.slug
      val seasonSlug = event.season?.slug?.takeIf { it.isNotBlank() }
      val seasonNameCandidate = event.season?.displayName ?: event.season?.name ?: event.season?.abbreviation
      val canonicalSeasonSlug = LeagueCatalog.canonicalSlugFromSeason(
        seasonSlug = seasonSlug,
        seasonDisplayName = seasonNameCandidate,
      )
      val noteMatchedSlug = competition.notes.orEmpty().firstNotNullOfOrNull { note ->
        LeagueCatalog.canonicalSlugFromName(note.headline)
          ?: LeagueCatalog.canonicalSlugFromName(note.text)
      }
      val matchedLeague = compLeague
        ?: linkSlug?.let { leaguesBySlug[it] }
        ?: canonicalSeasonSlug?.let { leaguesBySlug[it] }
        ?: seasonSlug?.takeIf { it != "all" && !LeagueCatalog.isStageSlug(it) }?.let { leaguesBySlug[it] }
        ?: espnLeagueId?.let { leaguesById[it] }
        ?: if (fallbackSlug != "all") leaguesBySlug[fallbackSlug] ?: topLeague else validLeaguesList.singleOrNull()

      val rawMatchedLeagueName = firstCleanLeagueText(
        matchedLeague?.name,
        matchedLeague?.shortName,
        matchedLeague?.midsizeName,
      )
      val rawSeasonDisplay = firstCleanLeagueText(
        event.season?.displayName,
        event.season?.name,
      )
      val nameMatchedSlug = LeagueCatalog.canonicalSlugFromName(rawMatchedLeagueName)
        ?: LeagueCatalog.canonicalSlugFromName(rawSeasonDisplay)
        ?: LeagueCatalog.canonicalSlugFromName(matchedLeague?.abbreviation)
        ?: LeagueCatalog.canonicalSlugFromName(event.season?.abbreviation)
        ?: noteMatchedSlug
        ?: linkHint.nameSlug

      val cleanedMatchedLeague = rawMatchedLeagueName?.let(ArabicFootballTranslator::cleanLeagueSourceName)
        ?.takeIf { it.isNotBlank() && !LeagueCatalog.isStageSlug(it) && !it.equals("soccer", ignoreCase = true) }
      val cleanedDisplay = rawSeasonDisplay?.let(ArabicFootballTranslator::cleanLeagueSourceName)
        ?.takeIf { it.isNotBlank() && !LeagueCatalog.isStageSlug(it) && !it.equals("soccer", ignoreCase = true) }

      val rawResolvedSlug = matchedLeague?.slug?.takeIf {
        it.isNotBlank() && it != "all" && !LeagueCatalog.isStageSlug(it)
      }
        ?: linkSlug?.takeIf { it != "all" }
        ?: espnLeagueId?.let { LeagueCatalog.slugByEspnId(it) }
        ?: canonicalSeasonSlug?.takeIf { it != "all" }
        ?: nameMatchedSlug
        ?: fallbackSlug.takeIf { it != "all" && !LeagueCatalog.isStageSlug(it) }
        ?: seasonSlug?.takeIf { fallbackSlug == "all" && it != "all" && !LeagueCatalog.isStageSlug(it) }
        ?: espnLeagueId?.let { "espn.$it" }
        ?: deriveSlugFromCleanLeagueName(cleanedMatchedLeague ?: cleanedDisplay)
        ?: fallbackSlug
      val leagueSlug = LeagueCatalog.canonicalSlugOrSelf(rawResolvedSlug).ifBlank { fallbackSlug }

      val leagueLookupName = rawMatchedLeagueName ?: rawSeasonDisplay ?: leagueSlug
      val leagueName = cleanedMatchedLeague ?: cleanedDisplay ?: leagueSlug
      val leagueLogo = pickBestLogo(matchedLeague?.logos)
        ?.also { rememberLearnedLeagueLogo(leagueSlug, it) }
        ?: matchedLeague?.id?.takeIf { it != "0" && it != "46" }?.let { buildLeagueCdnLogo(it) }
        ?: espnLeagueId?.let { buildLeagueCdnLogo(it) }
        ?: LeagueCatalog.fallbackLeagueLogoUrl(leagueSlug)
      parseCompetitionToMatch(
        eventId = event.id ?: competition.id ?: return@mapNotNull null,
        eventDate = event.date ?: competition.date.orEmpty(),
        competition = competition,
        leagueSlug = leagueSlug,
        leagueName = leagueName,
        leagueLogoUrl = leagueLogo,
        leagueLookupName = leagueLookupName,
        fetchedAtMs = fetchedAtMs,
      )
    }
  }

  private fun parseCompetitionToMatch(
    eventId: String,
    eventDate: String,
    competition: EspnCompetitionDto,
    leagueSlug: String,
    leagueName: String,
    leagueLogoUrl: String?,
    leagueLookupName: String = leagueName,
    fetchedAtMs: Long = 0L,
  ): MatchItem? {
    val competitors = competition.competitors.orEmpty()
    val homeComp = competitors.firstOrNull { it.homeAway.equals("home", ignoreCase = true) }
      ?: competitors.getOrNull(0)
      ?: return null
    val awayComp = competitors.firstOrNull { it.homeAway.equals("away", ignoreCase = true) }
      ?: competitors.getOrNull(1)
      ?: return null

    val statusType = competition.status?.type
    val statusName = statusType?.name?.uppercase().orEmpty()
    val status = resolveMatchStatus(statusType)

    val epochMillis = parseIsoMillis(eventDate)
    val kickoffFormatted = formatLocalTime(epochMillis)
    val minuteDisplay = resolveMinuteDisplay(
      status = status,
      displayClock = competition.status?.displayClock,
      shortDetail = statusType?.shortDetail,
      statusName = statusName,
      kickoffTime = kickoffFormatted,
    )

    val homeId = homeComp.team?.id ?: homeComp.id ?: "home_$eventId"
    val awayId = awayComp.team?.id ?: awayComp.id ?: "away_$eventId"

    val homeTeam = TeamInfo(
      id = homeId,
      name = homeComp.team?.displayName ?: homeComp.team?.name ?: "Home",
      arabicName = LeagueCatalog.arabicTeamName(
        rawName = homeComp.team?.displayName ?: homeComp.team?.name ?: "Home",
        shortDisplayName = homeComp.team?.shortDisplayName,
      ),
      abbreviation = homeComp.team?.abbreviation ?: "",
      logoUrl = resolveTeamLogo(homeComp.team),
      score = if (status == MatchStatus.UPCOMING ||
        status == MatchStatus.POSTPONED ||
        status == MatchStatus.CANCELED
      ) {
        null
      } else {
        homeComp.score?.trim()?.let { it.toIntOrNull() ?: it.toDoubleOrNull()?.toInt() }
      },
      isWinner = homeComp.winner == true,
      record = homeComp.records?.firstOrNull()?.summary,
    )

    val awayTeam = TeamInfo(
      id = awayId,
      name = awayComp.team?.displayName ?: awayComp.team?.name ?: "Away",
      arabicName = LeagueCatalog.arabicTeamName(
        rawName = awayComp.team?.displayName ?: awayComp.team?.name ?: "Away",
        shortDisplayName = awayComp.team?.shortDisplayName,
      ),
      abbreviation = awayComp.team?.abbreviation ?: "",
      logoUrl = resolveTeamLogo(awayComp.team),
      score = if (status == MatchStatus.UPCOMING ||
        status == MatchStatus.POSTPONED ||
        status == MatchStatus.CANCELED
      ) {
        null
      } else {
        awayComp.score?.trim()?.let { it.toIntOrNull() ?: it.toDoubleOrNull()?.toInt() }
      },
      isWinner = awayComp.winner == true,
      record = awayComp.records?.firstOrNull()?.summary,
    )

    val keyEvents = parseDetails(competition.details, homeId)

    val normalizedFetchedAtMs = fetchedAtMs.takeIf { it > 0L } ?: 0L
    return MatchItem(
      id = eventId,
      leagueSlug = leagueSlug,
      leagueName = leagueName,
      leagueArabicName = LeagueCatalog.arabicLeagueName(leagueSlug, leagueLookupName),
      leagueLogoUrl = leagueLogoUrl,
      dateIso = eventDate,
      epochMillis = epochMillis,
      kickoffTimeFormatted = kickoffFormatted,
      status = status,
      statusCode = statusName,
      minuteDisplay = minuteDisplay,
      venueName = ArabicFootballTranslator.translateLocation(competition.venue?.fullName),
      venueCity = ArabicFootballTranslator.translateLocation(competition.venue?.address?.city),
      homeTeam = homeTeam,
      awayTeam = awayTeam,
      keyEvents = keyEvents,
      liveClockSeconds = if (status == MatchStatus.LIVE) competition.status?.clock?.toInt()?.takeIf { it >= 0 } else null,
      clockFetchedAtMs = if (status == MatchStatus.LIVE) normalizedFetchedAtMs else 0L,
      fetchedAtMs = normalizedFetchedAtMs,
    )
  }

  private fun resolveMinuteDisplay(
    status: MatchStatus,
    displayClock: String?,
    shortDetail: String?,
    statusName: String,
    kickoffTime: String,
  ): String {
    return when (status) {
      MatchStatus.LIVE -> when {
        statusName.contains("HALFTIME") ||
          shortDetail.equals("HT", true) ||
          shortDetail.equals("Halftime", true) -> "استراحة"
        statusName.contains("DELAY") -> "متأخرة"
        !displayClock.isNullOrBlank() -> displayClock
        !shortDetail.isNullOrBlank() -> mapStatusDetailToArabic(shortDetail)
        else -> "مباشر"
      }
      MatchStatus.FINISHED -> when {
        statusName.contains("PEN") ||
          shortDetail.equals("PK", true) ||
          shortDetail.equals("PEN", true) ||
          shortDetail.equals("AP", true) ||
          shortDetail?.contains("PEN", true) == true ||
          shortDetail?.contains("PK", true) == true -> "ركلات الترجيح"
        statusName.contains("AET") || shortDetail?.contains("AET", true) == true -> "بعد الإضافي"
        else -> "انتهت"
      }
      MatchStatus.POSTPONED -> "مؤجلة"
      MatchStatus.CANCELED -> "ملغاة"
      MatchStatus.ABANDONED -> "توقفت نهائياً"
      MatchStatus.SUSPENDED -> "متوقفة"
      MatchStatus.UNKNOWN -> "غير محددة"
      MatchStatus.UPCOMING -> kickoffTime
    }
  }

  internal fun resolveMatchStatus(statusType: EspnStatusTypeDto?): MatchStatus {
    val state = statusType?.state?.trim()?.lowercase(Locale.US).orEmpty()
    val statusName = statusType?.name?.trim()?.uppercase(Locale.US).orEmpty()
    val shortDetail = statusType?.shortDetail?.trim()?.uppercase(Locale.US).orEmpty()
    val detail = statusType?.detail?.trim()?.uppercase(Locale.US).orEmpty()

    val isExplicitAbandonedName = statusName == "STATUS_ABANDONED" || statusName.contains("ABANDON")
    val isExplicitCanceledName = statusName == "STATUS_CANCELED" ||
      statusName == "STATUS_CANCELLED" ||
      statusName.contains("CANCEL")
    val isExplicitPostponedName = statusName == "STATUS_POSTPONED" || statusName.contains("POSTPON")
    val isExplicitSuspendedName = statusName == "STATUS_SUSPENDED" ||
      statusName == "STATUS_INTERRUPTED" ||
      statusName.contains("SUSPEND") ||
      statusName.contains("INTERRUPT")

    val finishedShortDetails = setOf(
      "FT",
      "AET",
      "AP",
      "PEN",
      "FT-PENS",
      "FT_PENS",
      "FINAL",
      "FINAL/OT",
      "FINAL/PEN",
      "FINAL/AP",
      "FINAL/AET",
    )
    val isExactFinishedName = statusName == "STATUS_FULL_TIME" ||
      statusName == "STATUS_FINAL" ||
      statusName == "STATUS_FINAL_AET" ||
      statusName == "STATUS_FINAL_PEN" ||
      statusName == "STATUS_FINAL_OT" ||
      statusName == "STATUS_END_OF_REGULATION" ||
      (statusName.startsWith("STATUS_FINAL") && !statusName.contains("SEMI") && !statusName.contains("QUARTER"))
    val isExactFinishedDetail = detail == "FINAL" ||
      detail == "FULL TIME" ||
      detail == "FULL-TIME" ||
      detail == "FINAL - PENALTIES" ||
      detail == "FINAL/PENALTIES" ||
      detail == "FINAL - AFTER PENALTIES" ||
      detail == "AFTER PENALTIES" ||
      detail == "FINAL/AET" ||
      detail == "FINAL - AET"

    return when {
      isExplicitAbandonedName -> MatchStatus.ABANDONED
      isExplicitCanceledName -> MatchStatus.CANCELED
      isExplicitPostponedName -> MatchStatus.POSTPONED
      isExplicitSuspendedName -> MatchStatus.SUSPENDED
      state != "in" && state != "post" &&
        (shortDetail.contains("ABANDON") || detail.contains("ABANDON")) -> MatchStatus.ABANDONED
      state != "in" && state != "post" &&
        (shortDetail.contains("CANCEL") || detail.contains("CANCEL")) -> MatchStatus.CANCELED
      state != "in" && state != "post" &&
        (shortDetail.contains("POSTPON") || detail.contains("POSTPON")) -> MatchStatus.POSTPONED
      state != "in" && state != "post" &&
        (shortDetail.contains("SUSPEND") || shortDetail.contains("INTERRUPT") ||
          detail.contains("SUSPEND") || detail.contains("INTERRUPT")) -> MatchStatus.SUSPENDED
      state == "in" -> MatchStatus.LIVE
      state == "post" ||
        statusType?.completed == true ||
        isExactFinishedName ||
        shortDetail in finishedShortDetails ||
        isExactFinishedDetail -> MatchStatus.FINISHED
      state == "pre" -> MatchStatus.UPCOMING
      else -> MatchStatus.UNKNOWN
    }
  }

  private fun mapStatusDetailToArabic(raw: String): String {
    val lower = raw.lowercase().trim()
    return when {
      lower == "ht" || lower.contains("half") -> "استراحة"
      lower == "ft" || lower.contains("full") -> "انتهت"
      lower.contains("delay") -> "متأخرة"
      lower.contains("suspend") -> "متوقفة"
      lower.contains("abandon") -> "توقفت نهائياً"
      lower.contains("cancel") -> "ملغاة"
      lower.contains("postpon") -> "مؤجلة"
      lower.any { it.isDigit() } -> raw
      else -> "مباشر"
    }
  }

  private fun parseDetails(
    details: List<EspnDetailDto>?,
    homeTeamId: String,
  ): List<MatchEvent> {
    if (details.isNullOrEmpty()) return emptyList()
    val parsed = details.mapIndexedNotNull { index, detail ->
      val typeTextLower = detail.type?.text?.lowercase().orEmpty()
      val isMissedPenaltyText = typeTextLower.contains("missed penalty") ||
        typeTextLower.contains("penalty missed") ||
        typeTextLower.contains("penalty saved") ||
        typeTextLower.contains("saved penalty")
      val type = when {
        detail.ownGoal == true -> MatchEventType.OWN_GOAL
        detail.redCard == true -> MatchEventType.RED_CARD
        detail.yellowCard == true -> MatchEventType.YELLOW_CARD
        detail.penaltyKick == true && (detail.scoringPlay == false || isMissedPenaltyText) -> MatchEventType.MISSED_PENALTY
        detail.scoringPlay != true && isMissedPenaltyText -> MatchEventType.MISSED_PENALTY
        detail.penaltyKick == true -> MatchEventType.PENALTY_GOAL
        detail.scoringPlay == true -> MatchEventType.GOAL
        else -> return@mapIndexedNotNull null
      }
      val athlete = detail.athletesInvolved?.firstOrNull()?.let {
        it.displayName?.takeIf { n -> n.isNotBlank() } ?: it.shortName
      } ?: detail.type?.text ?: ""
      val clockStr = detail.clock?.displayValue ?: ""
      val resolvedPeriod = detail.period?.number?.takeIf { it > 0 } ?: inferPeriodFromClock(clockStr)
      MatchEvent(
        id = "detail_$index",
        clock = clockStr,
        type = type,
        playerName = ArabicFootballTranslator.translatePersonName(athlete),
        isHomeTeam = detail.team?.id == homeTeamId,
        period = resolvedPeriod,
      )
    }
    return sortEventsDescending(parsed)
  }

  private fun parseKeyEvents(
    events: List<EspnKeyEventDto>?,
    homeTeamId: String,
  ): List<MatchEvent> {
    if (events.isNullOrEmpty()) return emptyList()
    val parsed = events.mapIndexedNotNull { index, item ->
      val typeText = item.type?.text?.lowercase().orEmpty()
      val textLower = item.text?.lowercase().orEmpty()
      val isMissedPenalty = item.scoringPlay != true && (
        typeText.contains("missed penalty") ||
          typeText.contains("penalty missed") ||
          typeText.contains("penalty saved") ||
          typeText.contains("saved penalty") ||
          (typeText.contains("penalty") && (
            typeText.contains("miss") ||
              typeText.contains("save") ||
              typeText.contains("fail") ||
              typeText.contains("wide") ||
              typeText.contains("post") ||
              typeText.contains("crossbar")
            )) ||
          textLower.contains("missed penalty") ||
          textLower.contains("penalty missed") ||
          textLower.contains("misses penalty") ||
          textLower.contains("misses a penalty") ||
          textLower.contains("penalty saved") ||
          textLower.contains("fails to convert")
        )
      val type = when {
        item.scoringPlay == true && textLower.contains("own goal") -> MatchEventType.OWN_GOAL
        item.scoringPlay == true && (textLower.contains("penalty") || typeText.contains("penalty")) -> MatchEventType.PENALTY_GOAL
        isMissedPenalty -> MatchEventType.MISSED_PENALTY
        item.scoringPlay == true || typeText.contains("goal") -> MatchEventType.GOAL
        typeText.contains("red card") -> MatchEventType.RED_CARD
        typeText.contains("yellow card") -> MatchEventType.YELLOW_CARD
        typeText.contains("substitution") -> MatchEventType.SUBSTITUTION
        else -> return@mapIndexedNotNull null
      }
      val primaryPlayer = item.participants?.firstOrNull()?.athlete?.let {
        it.displayName?.takeIf { n -> n.isNotBlank() } ?: it.shortName
      } ?: item.shortText ?: item.text ?: ""
      val secondaryPlayer = item.participants?.getOrNull(1)?.athlete?.let {
        it.displayName?.takeIf { n -> n.isNotBlank() } ?: it.shortName
      }
      val clockStr = item.clock?.displayValue ?: ""
      val resolvedPeriod = item.period?.number?.takeIf { it > 0 } ?: inferPeriodFromClock(clockStr)
      MatchEvent(
        id = item.id ?: "event_$index",
        clock = clockStr,
        type = type,
        playerName = ArabicFootballTranslator.translatePersonName(primaryPlayer),
        secondaryPlayerName = secondaryPlayer?.let {
          ArabicFootballTranslator.translatePersonName(it)
        },
        isHomeTeam = item.team?.id == homeTeamId,
        period = resolvedPeriod,
      )
    }
    return sortEventsDescending(parsed)
  }

  private fun sortEventsDescending(events: List<MatchEvent>): List<MatchEvent> {
    return events
      .withIndex()
      .sortedWith(
        compareByDescending<IndexedValue<MatchEvent>> {
          val p = it.value.period
          if (p > 0) p else inferPeriodFromClock(it.value.clock)
        }
          .thenByDescending { eventClockSortKey(it.value.clock) }
          .thenByDescending { it.index },
      )
      .map { it.value }
  }

  private fun inferPeriodFromClock(clock: String): Int {
    val match = CLOCK_PERIOD_REGEX.find(clock) ?: return 0
    val base = match.groupValues[1].toIntOrNull() ?: return 0
    return when {
      base <= 45 -> 1
      base <= 90 -> 2
      else -> 3
    }
  }

  private fun eventClockSortKey(clock: String): Int {
    val match = CLOCK_SORT_REGEX.find(clock) ?: return -1
    val base = match.groupValues[1].toIntOrNull() ?: 0
    val added = match.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
    return base * 100 + added
  }

  private fun parseStats(
    teams: List<EspnBoxscoreTeamDto>?,
    homeTeamId: String,
    headerCompetition: EspnCompetitionDto? = null,
  ): List<MatchStatItem> {
    val boxscoreStats = if (!teams.isNullOrEmpty() && teams.size >= 2) {
      val homeStatsTeam = teams.firstOrNull { it.team?.id == homeTeamId } ?: teams[0]
      val awayStatsTeam = teams.firstOrNull { it.team?.id != homeStatsTeam.team?.id } ?: teams[1]

      val awayByName = awayStatsTeam.statistics.orEmpty().associateBy { it.name ?: it.label.orEmpty() }
      val priorityOrder = listOf(
        "possessionPct",
        "totalShots",
        "shotsOnTarget",
        "wonCorners",
        "foulsCommitted",
        "offsides",
        "yellowCards",
        "redCards",
        "accuratePasses",
        "passPct",
        "saves",
        "totalGoals",
        "goalsConceded",
        "goalAssists",
        "goalDifference",
      )

      val homeStats = homeStatsTeam.statistics.orEmpty()
        .sortedBy { stat ->
          val idx = priorityOrder.indexOf(stat.name)
          if (idx >= 0) idx else 100
        }

      homeStats.mapNotNull { hStat ->
        val key = hStat.name ?: hStat.label ?: return@mapNotNull null
        val aStat = awayByName[key] ?: return@mapNotNull null
        val hVal = hStat.displayValue ?: return@mapNotNull null
        val aVal = aStat.displayValue ?: return@mapNotNull null

        val hNum = hVal.replace("%", "").trim().toFloatOrNull() ?: 0f
        val aNum = aVal.replace("%", "").trim().toFloatOrNull() ?: 0f
        val ratio = computeStatRatio(hNum, aNum)

        MatchStatItem(
          label = LeagueCatalog.arabicStatLabel(hStat.name, hStat.label),
          homeValue = hVal,
          awayValue = aVal,
          homeRatio = ratio,
          key = key,
        )
      }
    } else {
      emptyList()
    }

    val competitors = headerCompetition?.competitors.orEmpty()
    val hasPointsAlready = boxscoreStats.any { it.key == "points" }
    val pointsStat = if (!hasPointsAlready && competitors.size >= 2 && boxscoreStats.any {
        it.key in setOf("totalGoals", "goalsConceded", "goalDifference", "goalAssists")
      }
    ) {
      val homeComp = competitors.firstOrNull { it.homeAway.equals("home", true) || it.team?.id == homeTeamId }
      val awayComp = competitors.firstOrNull { it.homeAway.equals("away", true) || it.team?.id != homeTeamId }
      val homePts = (homeComp?.record ?: homeComp?.records)?.firstOrNull { it.type == "points" }?.displayValue
      val awayPts = (awayComp?.record ?: awayComp?.records)?.firstOrNull { it.type == "points" }?.displayValue
      if (!homePts.isNullOrBlank() && !awayPts.isNullOrBlank()) {
        val hNum = homePts.toFloatOrNull() ?: 0f
        val aNum = awayPts.toFloatOrNull() ?: 0f
        MatchStatItem(
          label = LeagueCatalog.arabicStatLabel("points", "Points"),
          homeValue = homePts,
          awayValue = awayPts,
          homeRatio = computeStatRatio(hNum, aNum),
          key = "points",
        )
      } else {
        null
      }
    } else {
      null
    }

    return if (pointsStat != null) listOf(pointsStat) + boxscoreStats else boxscoreStats
  }

  private fun computeStatRatio(hNum: Float, aNum: Float): Float {
    val minVal = minOf(hNum, aNum)
    val adjH = if (minVal < 0f) hNum - minVal else hNum
    val adjA = if (minVal < 0f) aNum - minVal else aNum
    val total = adjH + adjA
    return if (total > 0f) (adjH / total).coerceIn(0f, 1f) else 0.5f
  }

  private fun parseRecentGames(
    lastFiveList: List<com.example.data.remote.EspnTeamLastFiveDto>?,
    teamId: String,
  ): List<RecentMatchResult> {
    if (lastFiveList.isNullOrEmpty()) return emptyList()
    val teamEntry = lastFiveList.firstOrNull { it.team?.id == teamId } ?: return emptyList()
    return teamEntry.events.orEmpty()
      .sortedByDescending { parseIsoMillis(it.gameDate.orEmpty()) }
      .take(5)
      .mapIndexedNotNull { idx, game ->
        val oppNameRaw = game.opponent?.displayName ?: game.opponent?.name ?: return@mapIndexedNotNull null
        val result = game.gameResult?.trim()?.uppercase().orEmpty()
        val score = game.score?.trim().orEmpty()
        if (score.isBlank()) return@mapIndexedNotNull null
        val epoch = parseIsoMillis(game.gameDate.orEmpty())
        val dateStr = if (epoch > 0L) {
          RECENT_DATE_FORMAT.get()!!.format(epoch)
        } else {
          ""
        }
        RecentMatchResult(
          id = game.id ?: "recent_${teamId}_$idx",
          opponentArabicName = LeagueCatalog.arabicTeamName(oppNameRaw, game.opponent?.shortDisplayName),
          opponentLogoUrl = normalizeImageUrl(game.opponentLogo ?: game.opponent?.logo),
          opponentId = game.opponent?.id,
          score = score,
          resultCode = result,
          isHomeGame = game.atVs?.equals("vs", ignoreCase = true) == true,
          dateLabel = dateStr,
        )
      }
  }

  private fun resolveRoundLabel(
    summary: EspnMatchSummaryResponse,
    comp: EspnCompetitionDto?,
  ): String? {
    val weekText = summary.header?.week?.text?.trim()?.takeIf { it.isNotBlank() }
    if (weekText != null && isKnockoutRoundText(weekText)) {
      return translateRoundText(weekText)
    }

    val candidateNote = comp?.notes.orEmpty().firstNotNullOfOrNull { note ->
      val text = (note.headline ?: note.text)?.trim()?.takeIf { it.isNotBlank() } ?: return@firstNotNullOfOrNull null
      val lower = text.lowercase()
      if (lower.contains("advances") || note.type == "event-ingest-note") null else text
    }
    if (candidateNote != null && isKnockoutRoundText(candidateNote)) {
      return translateRoundText(candidateNote)
    }

    val weekNumber = summary.header?.week?.number
    if (weekNumber != null && weekNumber > 0) {
      return "الجولة $weekNumber"
    }
    if (weekText != null) {
      return translateRoundText(weekText)
    }

    return candidateNote?.let(::translateRoundText)
  }

  private fun isKnockoutRoundText(raw: String): Boolean {
    val lower = raw.lowercase()
    return lower.contains("round of") ||
      lower.contains("quarterfinal") ||
      lower.contains("quarter-final") ||
      lower.contains("semifinal") ||
      lower.contains("semi-final") ||
      lower == "final" ||
      lower.endsWith(" final") ||
      lower.contains("third place") ||
      lower.contains("playoff") ||
      lower.contains("play-off") ||
      lower.contains("group stage") ||
      lower.contains("league phase")
  }

  private fun translateRoundText(raw: String): String {
    val lower = raw.lowercase().trim()
    val legSuffix = when {
      lower.contains("1st leg") || lower.contains("first leg") || lower.contains("leg 1") -> " (الذهاب)"
      lower.contains("2nd leg") || lower.contains("second leg") || lower.contains("leg 2") -> " (الإياب)"
      else -> ""
    }
    val base = when {
      lower.contains("round of 64") -> "دور الـ 64"
      lower.contains("round of 32") -> "دور الـ 32"
      lower.contains("round of 16") -> "دور الـ 16"
      lower.contains("quarterfinal") || lower.contains("quarter-final") -> "ربع النهائي"
      lower.contains("semifinal") || lower.contains("semi-final") -> "نصف النهائي"
      lower == "final" || lower.endsWith(" final") -> "النهائي"
      lower.contains("third place") -> "تحديد المركز الثالث"
      lower.contains("extra preliminary") -> "الدور التمهيدي الإضافي"
      lower.contains("preliminary round") -> "الدور التمهيدي"
      lower.contains("qualifying") -> "الأدوار التمهيدية"
      lower.contains("first round") -> "الدور الأول"
      lower.contains("second round") -> "الدور الثاني"
      lower.contains("third round") -> "الدور الثالث"
      lower.contains("fourth round") -> "الدور الرابع"
      lower.contains("fifth round") -> "الدور الخامس"
      lower.contains("group stage") -> "مرحلة المجموعات"
      lower.contains("knockout") && lower.contains("play") -> "ملحق الأدوار الإقصائية"
      lower.contains("play-in") -> "تصفيات الملحق"
      lower.contains("playoff") || lower.contains("play-off") -> "المباريات الفاصلة"
      else -> {
        val matchweekDigits = ROUND_DIGITS_REGEX.find(lower)?.groupValues?.getOrNull(1)
        when {
          matchweekDigits != null -> "الجولة $matchweekDigits"
          lower.contains("league phase") || lower.contains("league stage") -> "مرحلة الدوري"
          lower == "1st leg" || lower == "first leg" -> return "مباراة الذهاب"
          lower == "2nd leg" || lower == "second leg" -> return "مباراة الإياب"
          else -> ArabicFootballTranslator.toArabicText(raw, stripClubCodes = false)
        }
      }
    }
    return base + legSuffix
  }

  private fun resolveRefereeName(
    gameInfo: com.example.data.remote.EspnGameInfoDto?,
    comp: EspnCompetitionDto?,
  ): String? {
    val officials = gameInfo?.officials.orEmpty() + comp?.officials.orEmpty()
    if (officials.isEmpty()) return null
    val mainRef = officials.firstOrNull { official ->
      val pos = (official.position?.name ?: official.position?.displayName).orEmpty().lowercase()
      pos.contains("referee") && !pos.contains("assistant") && !pos.contains("fourth")
    } ?: officials.firstOrNull()
    val name = (mainRef?.displayName ?: mainRef?.fullName)?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return ArabicFootballTranslator.translatePersonName(name)
  }

  private fun resolveCommentatorName(gameInfo: com.example.data.remote.EspnGameInfoDto?): String? {
    val raw = gameInfo?.commentator?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return ArabicFootballTranslator.translatePersonName(raw)
  }

  private fun resolveBroadcasters(
    summary: EspnMatchSummaryResponse,
    comp: EspnCompetitionDto?,
  ): List<String> {
    return (summary.broadcasts.orEmpty() + comp?.broadcasts.orEmpty())
      .mapNotNull { it.media?.shortName?.trim()?.ifBlank { null } ?: it.media?.name?.trim()?.ifBlank { null } }
      .distinct()
  }

  internal data class EspnLineupSource(
    val player: MatchLineupPlayer,
    val rawName: String,
    val athleteId: String? = null,
    val teamId: String? = null,
  )

  private fun parseRosterPlayerSources(rosterDto: EspnRosterDto?): List<EspnLineupSource> {
    val teamId = rosterDto?.team?.id?.trim()?.takeIf { it.isNotEmpty() }
    return rosterDto?.roster.orEmpty().mapNotNull { entry: EspnRosterEntryDto ->
      if (entry.active == false || entry.didNotPlay == true) return@mapNotNull null
      val name = entry.athlete?.displayName?.takeIf { it.isNotBlank() }
        ?: entry.athlete?.shortName?.takeIf { it.isNotBlank() }
        ?: return@mapNotNull null
      val posAbbr = entry.position?.abbreviation?.trim().orEmpty()
      val posName = (entry.position?.displayName ?: entry.position?.name)?.trim().orEmpty()
      EspnLineupSource(
        player = MatchLineupPlayer(
          name = ArabicFootballTranslator.translatePersonName(name),
          jersey = entry.jersey?.takeIf { it.isNotBlank() } ?: "-",
          position = if (posAbbr.isNotEmpty()) posAbbr else posName,
          isStarter = entry.starter == true,
          formationPlace = entry.formationPlace?.trim()?.toIntOrNull() ?: 0,
          positionName = posName,
          subbedIn = entry.subbedIn == true,
          subbedOut = entry.subbedOut == true,
        ),
        rawName = name,
        athleteId = entry.athlete?.id?.trim()?.takeIf { it.isNotEmpty() },
        teamId = teamId,
      )
    }
  }

  private fun parseRosterPlayers(rosterDto: EspnRosterDto?): List<MatchLineupPlayer> {
    return parseRosterPlayerSources(rosterDto).map { it.player }
  }

  private fun parseAbsentPlayers(
    summary: EspnMatchSummaryResponse,
    teamId: String,
    rosterDto: EspnRosterDto?,
    teamEvents: List<MatchEvent>,
  ): List<AbsentPlayer> {
    val result = mutableListOf<AbsentPlayer>()

    // 1) Team injuries / suspensions from summary.injuries
    summary.injuries.orEmpty()
      .filter { it.team?.id == teamId }
      .flatMap { it.injuries.orEmpty() }
      .forEach { inj ->
        val rawName = inj.athlete?.displayName?.takeIf { it.isNotBlank() }
          ?: inj.athlete?.shortName?.takeIf { it.isNotBlank() }
          ?: return@forEach
        val (type, label) = classifyAbsenceReason(
          status = inj.status,
          typeText = inj.type?.description ?: inj.type?.name,
          detailText = inj.details?.detail ?: inj.details?.type,
          comment = inj.shortComment ?: inj.longComment,
        )
        result += AbsentPlayer(
          name = ArabicFootballTranslator.translatePersonName(rawName),
          jersey = inj.athlete?.jersey?.takeIf { it.isNotBlank() } ?: "-",
          position = translatePositionShort(
            inj.athlete?.position?.abbreviation ?: inj.athlete?.position?.displayName,
          ),
          reasonType = type,
          reasonLabel = label,
        )
      }

    // 2) Inactive / did-not-play / red-carded players in match roster
    rosterDto?.roster.orEmpty().forEach { entry ->
      val rawName = entry.athlete?.shortName ?: entry.athlete?.displayName ?: return@forEach
      val arabicName = ArabicFootballTranslator.translatePersonName(rawName)
      val jersey = entry.jersey?.takeIf { it.isNotBlank() } ?: "-"
      val position = translatePositionShort(
        entry.position?.abbreviation ?: entry.position?.displayName,
      )

      val redPlay = entry.plays?.firstOrNull { it.redCard == true }
      val hasRedStat = entry.stats?.any {
        it.name.equals("redCards", ignoreCase = true) && (it.value ?: 0.0) > 0.0
      } == true
      if (redPlay != null || hasRedStat) {
        val minute = redPlay?.clock?.displayValue?.takeIf { it.isNotBlank() }
        result += AbsentPlayer(
          name = arabicName,
          jersey = jersey,
          position = position,
          reasonType = AbsenceReasonType.RED_CARD,
          reasonLabel = if (minute != null) "طرد ($minute)" else "طرد",
        )
      }

      if (entry.active == false || entry.didNotPlay == true || !entry.injuries.isNullOrEmpty()) {
        val inj = entry.injuries?.firstOrNull()
        val (type, label) = classifyAbsenceReason(
          status = inj?.status,
          typeText = inj?.type?.description ?: inj?.type?.name,
          detailText = inj?.details?.detail ?: inj?.details?.type ?: entry.reason,
          comment = inj?.shortComment ?: inj?.longComment,
        )
        result += AbsentPlayer(
          name = arabicName,
          jersey = jersey,
          position = position,
          reasonType = type,
          reasonLabel = label,
        )
      }
    }

    // 3) Red cards from match events (fallback or adds minute if missing)
    teamEvents
      .filter { it.type == MatchEventType.RED_CARD && it.playerName.isNotBlank() }
      .forEach { event ->
        val existingIdx = result.indexOfFirst {
          it.reasonType == AbsenceReasonType.RED_CARD &&
            it.name.equals(event.playerName, ignoreCase = true)
        }
        if (existingIdx < 0) {
          result += AbsentPlayer(
            name = event.playerName,
            jersey = "-",
            position = "",
            reasonType = AbsenceReasonType.RED_CARD,
            reasonLabel = if (event.clock.isNotBlank()) "طرد (${event.clock})" else "طرد",
          )
        } else if (!result[existingIdx].reasonLabel.contains("(") && event.clock.isNotBlank()) {
          result[existingIdx] = result[existingIdx].copy(
            reasonLabel = "طرد (${event.clock})",
          )
        }
      }

    return result.distinctBy { "${it.name.lowercase()}_${it.reasonType}" }
  }

  private fun classifyAbsenceReason(
    status: String?,
    typeText: String?,
    detailText: String?,
    comment: String?,
  ): Pair<AbsenceReasonType, String> {
    val combined = listOfNotNull(status, typeText, detailText, comment)
      .joinToString(" ")
      .lowercase()
      .trim()

    return when {
      combined.contains("red card") || combined.contains("redcard") ->
        AbsenceReasonType.RED_CARD to "طرد"
      combined.contains("suspend") || combined.contains("ban") || combined.contains("yellow card") ->
        AbsenceReasonType.SUSPENSION to "إيقاف"
      combined.contains("knee") || combined.contains("acl") ->
        AbsenceReasonType.INJURY to "إصابة في الركبة"
      combined.contains("hamstring") ->
        AbsenceReasonType.INJURY to "إصابة في أوتار الركبة"
      combined.contains("ankle") ->
        AbsenceReasonType.INJURY to "إصابة في الكاحل"
      combined.contains("calf") ->
        AbsenceReasonType.INJURY to "إصابة في الساق"
      combined.contains("thigh") || combined.contains("quad") || combined.contains("groin") ->
        AbsenceReasonType.INJURY to "إصابة في الفخذ"
      combined.contains("muscle") || combined.contains("strain") ->
        AbsenceReasonType.INJURY to "إصابة عضلية"
      combined.contains("shoulder") ->
        AbsenceReasonType.INJURY to "إصابة في الكتف"
      combined.contains("back") ->
        AbsenceReasonType.INJURY to "إصابة في الظهر"
      combined.contains("foot") || combined.contains("toe") ->
        AbsenceReasonType.INJURY to "إصابة في القدم"
      combined.contains("concussion") || combined.contains("head") ->
        AbsenceReasonType.INJURY to "إصابة في الرأس"
      combined.contains("illness") || combined.contains("sick") ->
        AbsenceReasonType.INJURY to "وعكة صحية"
      combined.contains("doubt") || combined.contains("question") ->
        AbsenceReasonType.INJURY to "مشكوك في مشاركته"
      combined.contains("injur") || combined.contains("out") ->
        AbsenceReasonType.INJURY to "إصابة"
      else -> AbsenceReasonType.OTHER to "غائب"
    }
  }

  private fun rememberLearnedLeagueLogo(slug: String?, url: String?) {
    if (LeagueCatalog.rememberLeagueLogo(slug, url)) {
      _leagueLogosVersion.update { it + 1 }
    }
  }

  private fun registerScores365Competitions(competitions: List<Scores365CompetitionDto>?) {
    if (competitions.isNullOrEmpty()) return
    var anyAdded = false
    for (comp in competitions) {
      val compId = comp.id?.takeIf { it > 0L } ?: continue
      val slug = LeagueCatalog.canonicalSlugFromName(comp.name)
        ?: LeagueCatalog.canonicalSlugFromSeason(comp.nameForURL, comp.name)
        ?: continue
      val logoUrl = buildScores365CompetitionLogoUrl(compId, comp.imageVersion)
      if (LeagueCatalog.rememberLeagueLogo(slug, logoUrl)) {
        anyAdded = true
      }
    }
    if (anyAdded) {
      _leagueLogosVersion.update { it + 1 }
    }
  }

  private fun buildScores365CompetitionLogoUrl(compId: Long, imageVersion: Int?): String {
    val versionSegment = imageVersion?.takeIf { it > 0 }?.let { "/v$it" }.orEmpty()
    return "https://imagecache.365scores.com/image/upload/f_png,w_128,h_128,c_limit,q_auto:eco,dpr_2,d_Competitions:default.png$versionSegment/Competitions/$compId"
  }

  private fun triggerLazyCompetitionLogoSyncIfNeeded() {
    val api365 = scores365Api ?: return
    if (s365CompetitionSynced.get()) return
    val now = clock()
    if (!s365CompetitionSyncAttempted.compareAndSet(false, true)) {
      val prevAttempt = lastS365SyncAttemptMs.get()
      if ((now - prevAttempt) in 0L until 60_000L) return
    }
    if (!s365SyncInFlight.compareAndSet(false, true)) return
    lastS365SyncAttemptMs.set(now)
    backgroundSyncScope.launch {
      try {
        syncScores365CompetitionLogos(api365)
      } finally {
        s365SyncInFlight.set(false)
      }
    }
  }

  private suspend fun syncScores365CompetitionLogos(api365: Scores365Api) {
    if (s365CompetitionSynced.get()) return
    runNetworkCatching {
      withTimeoutOrNull(5_000L) {
        val resp = api365.getCompetitions()
        val comps = resp.competitions.orEmpty()
        if (comps.isNotEmpty()) {
          registerScores365Competitions(comps)
          s365CompetitionSynced.set(true)
          return@withTimeoutOrNull
        }
        val now = clock()
        val todayStr = SCORES365_DATE_FORMAT.get()!!.format(now)
        val allResp = api365.getGamesForDate(startDate = todayStr, endDate = todayStr)
        allResp.games?.takeIf { it.isNotEmpty() }?.let { games ->
          scores365DayCache[todayStr] = CachedScores365Day(games, now)
        }
        val fallbackComps = allResp.competitions.orEmpty()
        if (fallbackComps.isNotEmpty()) {
          registerScores365Competitions(fallbackComps)
          s365CompetitionSynced.set(true)
        }
      }
    }
  }

  private suspend fun fetchScores365MatchDetailSafe(match: MatchItem): Scores365GameDetailDto? {
    val api365 = scores365Api ?: return null
    return withTimeoutOrNull(6_000L) {
      runNetworkCatching {
        val mappedGameId = scores365EventIdCache[match.id] ?: findScores365GameId(api365, match)
          ?.also { scores365EventIdCache[match.id] = it }
          ?: return@runNetworkCatching null
        api365.getGameDetails(mappedGameId).game
      }.getOrNull()
    }
  }

  internal suspend fun fetchScores365GamesForDay(
    api365: Scores365Api,
    dayStr: String,
    now: Long,
  ): List<Scores365GameSummaryDto> {
    val cached = scores365DayCache[dayStr]
    if (cached != null && (now - cached.cachedAtMs) in 0L until 300_000L) {
      return cached.games
    }
    return runCoalesced(inFlightScores365Days, dayStr, forceRefresh = false) {
      try {
        val response = api365.getGamesForDate(startDate = dayStr, endDate = dayStr)
        registerScores365Competitions(response.competitions)
        val fetched = response.games.orEmpty()
        if (fetched.isNotEmpty()) {
          scores365DayCache[dayStr] = CachedScores365Day(fetched, now)
        }
        Result.success(fetched)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }.getOrThrow()
  }

  private suspend fun findScores365GameId(
    api365: Scores365Api,
    match: MatchItem,
  ): Long? {
    val now = clock()
    val baseEpoch = if (match.epochMillis > 0L) match.epochMillis else now
    val formatter = SCORES365_DATE_FORMAT.get()!!
    val primaryDay = formatter.format(baseEpoch)
    val primaryGames = fetchScores365GamesForDay(api365, primaryDay, now)

    findBestMatching365GameId(primaryGames, match)?.let { return it }

    // Fallback to adjacent dates in parallel in case kickoff lies near midnight / timezone boundary
    val adjacentDays = listOf(-1L, 1L)
      .map { offsetDays -> formatter.format(baseEpoch + offsetDays * 86_400_000L) }
      .filter { it != primaryDay }
      .distinct()
    if (adjacentDays.isEmpty()) return null
    val adjacentMatches = coroutineScope {
      adjacentDays.map { adjDay ->
        async {
          runNetworkCatching { fetchScores365GamesForDay(api365, adjDay, now) }.getOrNull().orEmpty()
        }
      }.awaitAll()
    }
    for (adjGames in adjacentMatches) {
      findBestMatching365GameId(adjGames, match)?.let { return it }
    }
    return null
  }

  private fun findBestMatching365GameId(
    games: List<Scores365GameSummaryDto>,
    match: MatchItem,
  ): Long? {
    if (games.isEmpty()) return null
    var bestId: Long? = null
    var bestScore = 0
    for (game in games) {
      val gid = game.id ?: continue
      val homeScore = matchTeamNamesScore(
        espnName = match.homeTeam.name,
        espnArabic = match.homeTeam.arabicName,
        s365Name = game.homeCompetitor?.name,
        s365UrlSlug = game.homeCompetitor?.nameForURL,
      )
      if (homeScore <= 0) continue
      val awayScore = matchTeamNamesScore(
        espnName = match.awayTeam.name,
        espnArabic = match.awayTeam.arabicName,
        s365Name = game.awayCompetitor?.name,
        s365UrlSlug = game.awayCompetitor?.nameForURL,
      )
      if (awayScore <= 0) continue
      var totalScore = homeScore + awayScore
      val s365Epoch = parseIsoWithOffsetMillis(game.startTime)
      if (match.epochMillis > 0L && s365Epoch > 0L) {
        val diffHours = kotlin.math.abs(match.epochMillis - s365Epoch) / 3_600_000L
        if (diffHours <= 2) totalScore += 4 else if (diffHours <= 8) totalScore += 1
      }
      if (totalScore > bestScore) {
        bestScore = totalScore
        bestId = gid
      }
    }
    return if (bestScore >= 4) bestId else null
  }

  private fun matchTeamNamesScore(
    espnName: String,
    espnArabic: String,
    s365Name: String?,
    s365UrlSlug: String?,
  ): Int {
    val normEspnEn = normalizeMatchTeamToken(espnName)
    val normSlug = normalizeMatchTeamToken(s365UrlSlug?.replace('-', ' ').orEmpty())
    if (normEspnEn.isNotEmpty() && normSlug.isNotEmpty()) {
      if (normEspnEn == normSlug) return 5
      val espnTokens = normEspnEn.split(' ').filter { it.length >= 3 }.toSet()
      val slugTokens = normSlug.split(' ').filter { it.length >= 3 }.toSet()
      val overlap = espnTokens.intersect(slugTokens).size
      if (overlap > 0 && overlap >= minOf(espnTokens.size, slugTokens.size)) return 4
      if (normEspnEn.contains(normSlug) || normSlug.contains(normEspnEn)) return 3
      if (overlap > 0) return 2
    }

    val normEspnAr = normalizeArabicTeamToken(espnArabic)
    val normS365Ar = normalizeArabicTeamToken(s365Name.orEmpty())
    if (normEspnAr.isNotEmpty() && normS365Ar.isNotEmpty()) {
      if (normEspnAr == normS365Ar) return 5
      if (normEspnAr.contains(normS365Ar) || normS365Ar.contains(normEspnAr)) return 3
    }
    return 0
  }

  private fun normalizeMatchTeamToken(raw: String): String {
    val decomposed = Normalizer.normalize(raw, Normalizer.Form.NFD)
      .replace(DIACRITICS_REGEX, "")
      .lowercase(Locale.US)
      .replace("&", " ")
      .replace(NON_ALNUM_SPACE_REGEX, " ")
      .trim()
    return decomposed.split(WHITESPACE_REGEX)
      .filter { it.isNotEmpty() && it !in TEAM_STOP_WORDS }
      .joinToString(" ")
  }

  private fun normalizeArabicTeamToken(raw: String): String {
    return raw.trim()
      .replace('أ', 'ا')
      .replace('إ', 'ا')
      .replace('آ', 'ا')
      .replace('ة', 'ه')
      .replace('ى', 'ي')
      .replace("نادي ", "")
      .replace(WHITESPACE_REGEX, " ")
  }

  private fun parseIsoWithOffsetMillis(iso: String?): Long {
    if (iso.isNullOrBlank()) return 0L
    parseIsoMillis(iso).takeIf { it > 0L }?.let { return it }
    for (sdf in OFFSET_ISO_PARSERS.get()!!) {
      try {
        sdf.parse(iso)?.let { return it.time }
      } catch (_: Exception) {
      }
    }
    return 0L
  }

  private fun parseScores365AbsentPlayers(
    comp: Scores365CompetitorDto?,
    rootById: Map<Long, Scores365RootMemberDto>,
  ): List<AbsentPlayer> {
    val members = comp?.lineups?.members.orEmpty()
    if (members.isEmpty()) return emptyList()

    return members.mapNotNull { member ->
      if (member.status == 4) return@mapNotNull null
      val isMissing = member.status == 3 ||
        member.statusText.equals("Missing", ignoreCase = true) ||
        member.injury != null ||
        member.suspension != null ||
        member.hasRedCard == true
      if (!isMissing) return@mapNotNull null

      val root = member.id?.let { rootById[it] }
      val rawName = root?.name?.takeIf { it.isNotBlank() }
        ?: root?.shortName?.takeIf { it.isNotBlank() }
        ?: return@mapNotNull null
      val translatedName = ArabicFootballTranslator.translatePersonName(rawName)
      val jersey = root?.jerseyNumber?.takeIf { it > 0 }?.toString() ?: "-"

      val posText = translatePositionShort(
        member.position?.shortName ?: member.position?.name ?: member.formation?.shortName,
      )

      val (reasonType, reasonLabel) = classifyScores365Absence(member)
      AbsentPlayer(
        name = translatedName,
        jersey = jersey,
        position = posText,
        reasonType = reasonType,
        reasonLabel = reasonLabel,
      )
    }
  }

  private fun classifyScores365Absence(member: Scores365LineupMemberDto): Pair<AbsenceReasonType, String> {
    if (member.hasRedCard == true) {
      return AbsenceReasonType.RED_CARD to "طرد"
    }
    val susp = member.suspension
    if (susp != null) {
      val cleanReason = normalizeArabicAbsenceReason(susp.reason, defaultLabel = "إيقاف")
      val type = if (cleanReason.contains("طرد") || cleanReason.contains("حمراء")) {
        AbsenceReasonType.RED_CARD
      } else {
        AbsenceReasonType.SUSPENSION
      }
      return type to cleanReason
    }
    val inj = member.injury
    if (inj != null) {
      val imageUpper = inj.imageId?.uppercase().orEmpty()
      val rawReason = inj.reason?.trim().orEmpty()
      val lowerReason = rawReason.lowercase(Locale.US)
      if (imageUpper.contains("RED") || lowerReason.contains("red card") || rawReason.contains("طرد")) {
        return AbsenceReasonType.RED_CARD to normalizeArabicAbsenceReason(rawReason, "طرد")
      }
      if (imageUpper.contains("SUSP") || imageUpper.contains("YELLOW") || lowerReason.contains("suspend") || rawReason.contains("إيقاف") || rawReason.contains("ايقاف")) {
        return AbsenceReasonType.SUSPENSION to normalizeArabicAbsenceReason(rawReason, "إيقاف")
      }
      if (rawReason.isNotBlank()) {
        // Translate English reason if 365Scores left an untranslated string like "Knock injury"
        val hasArabic = rawReason.any { it in '\u0600'..'\u06FF' }
        return if (hasArabic) {
          AbsenceReasonType.INJURY to normalizeArabicAbsenceReason(rawReason, "إصابة")
        } else {
          classifyAbsenceReason(null, rawReason, inj.imageId, null)
        }
      }
      return AbsenceReasonType.INJURY to "إصابة"
    }
    return classifyAbsenceReason(member.statusText, member.reason, null, null)
  }

  private fun normalizeArabicAbsenceReason(raw: String?, defaultLabel: String): String {
    val trimmed = raw?.trim()?.takeIf { it.isNotBlank() } ?: return defaultLabel
    return trimmed
      .replace("اصابة في اوتار", "إصابة في أوتار")
      .replace("اصابة", "إصابة")
      .replace("ايقاف", "إيقاف")
      .replace("ارهاق", "إرهاق")
  }

  private fun mergeAbsentPlayers(
    espnAbsents: List<AbsentPlayer>,
    s365Absents: List<AbsentPlayer>,
  ): List<AbsentPlayer> {
    if (s365Absents.isEmpty()) return espnAbsents
    if (espnAbsents.isEmpty()) return s365Absents
    val merged = LinkedHashMap<String, AbsentPlayer>()
    espnAbsents.forEach { player ->
      val key = "${player.name.trim().lowercase()}_${player.reasonType}"
      merged[key] = player
    }
    s365Absents.forEach { player ->
      val key = "${player.name.trim().lowercase()}_${player.reasonType}"
      val existing = merged[key]
      if (existing == null) {
        merged[key] = player
      } else if (existing.position.isBlank() && player.position.isNotBlank()) {
        merged[key] = existing.copy(position = player.position)
      }
    }
    return merged.values.toList()
  }

  internal fun enrichLineupSourcesWith365Scores(
    espnSources: List<EspnLineupSource>,
    s365Comp: Scores365CompetitorDto?,
    s365RootById: Map<Long, Scores365RootMemberDto>,
    expectedEspnTeamId: String? = null,
    reliablePlayerIdMap: Map<String, Long> = emptyMap(),
  ): List<MatchLineupPlayer> {
    val espnLineup = espnSources.map { it.player }
    val s365Members = s365Comp?.lineups?.members.orEmpty()
    if (s365Members.isEmpty()) return espnLineup

    val espnHasStarters = espnLineup.any { it.isStarter }
    val s365HasStarters = s365Members.any { it.status == 1 }
    if (espnLineup.isEmpty() || (!espnHasStarters && s365HasStarters)) {
      // Fallback to 365Scores lineup (probable or official) if ESPN did not return active starters
      val from365 = s365Members.mapNotNull { member ->
        if (member.status != 1 && member.status != 2) return@mapNotNull null
        val root = member.id?.let { s365RootById[it] } ?: return@mapNotNull null
        val rawName = root.name?.takeIf { it.isNotBlank() }
          ?: root.shortName?.takeIf { it.isNotBlank() }
          ?: return@mapNotNull null
        val posName = member.formation?.shortName
          ?: member.position?.shortName
          ?: member.position?.name
          ?: ""
        MatchLineupPlayer(
          name = ArabicFootballTranslator.translatePersonName(rawName),
          jersey = root.jerseyNumber?.takeIf { it > 0 }?.toString() ?: "-",
          position = posName,
          isStarter = member.status == 1,
          formationPlace = member.yardFormation?.fieldPosition ?: 0,
          positionName = posName,
        )
      }
      if (from365.isNotEmpty() || espnLineup.isEmpty()) {
        return from365
      }
    }

    val validCandidates = s365Members
      .filter { it.status == 1 || it.status == 2 }
      .mapNotNull { m ->
        val root = m.id?.let { s365RootById[it] } ?: return@mapNotNull null
        m to root
      }
    if (validCandidates.isEmpty()) return espnLineup

    val needsPosEnrichment = espnLineup.any {
      it.isStarter && it.formationPlace == 0 && it.position.length <= 1
    }

    // Detect duplicate jerseys within each side so jersey number alone is never treated as unique.
    val espnJerseyCounts = espnSources
      .mapNotNull { parseValidJersey(it.player.jersey) }
      .groupingBy { it }
      .eachCount()
    val s365JerseyCounts = validCandidates
      .mapNotNull { (_, root) -> root.jerseyNumber?.takeIf { it > 0 } }
      .groupingBy { it }
      .eachCount()

    // Compute scored matches for each ESPN player; require multi-signal confidence & uniqueness.
    data class ScoredCandidate(val espnIdx: Int, val s365Idx: Int, val score: Int, val reliableIdMatch: Boolean)

    val candidateEdges = mutableListOf<ScoredCandidate>()
    for (espnIdx in espnSources.indices) {
      val src = espnSources[espnIdx]
      // Require explicit matching team scope; never silently bypass missing or mismatched teamId.
      if (expectedEspnTeamId.isNullOrBlank() || src.teamId.isNullOrBlank() || src.teamId != expectedEspnTeamId) {
        continue
      }
      val espnJersey = parseValidJersey(src.player.jersey)
      val reliableTargetId = src.athleteId?.let { reliablePlayerIdMap[it] }

      for (s365Idx in validCandidates.indices) {
        val (member, root) = validCandidates[s365Idx]
        val isReliableIdMatch = reliableTargetId != null &&
          (member.id == reliableTargetId || root.id == reliableTargetId)
        val s365Jersey = root.jerseyNumber?.takeIf { it > 0 }
        val jerseyMatched = espnJersey != null && s365Jersey != null && espnJersey == s365Jersey
        val jerseyConflicted = espnJersey != null && s365Jersey != null && espnJersey != s365Jersey
        val isDuplicateJersey = jerseyMatched &&
          ((espnJerseyCounts[espnJersey] ?: 0) > 1 || (s365JerseyCounts[espnJersey] ?: 0) > 1)

        val nameScore = computePlayerNameMatchScore(
          espnRawName = src.rawName,
          espnArabicName = src.player.name,
          s365Name = root.name,
          s365ShortName = root.shortName,
          s365UrlSlug = root.nameForURL,
        )

        if (isReliableIdMatch) {
          candidateEdges += ScoredCandidate(
            espnIdx = espnIdx,
            s365Idx = s365Idx,
            score = 100 + nameScore + (if (jerseyMatched) 3 else 0),
            reliableIdMatch = true,
          )
          continue
        }

        // Reject jersey conflicts and weak/missing name evidence unless resolved by a reliable player ID.
        if (jerseyConflicted) continue
        if (nameScore < 4) continue

        val totalScore = when {
          jerseyMatched && !isDuplicateJersey -> nameScore + 3
          jerseyMatched -> nameScore + 1
          else -> nameScore
        }
        val minRequired = when {
          jerseyMatched && !isDuplicateJersey -> 7
          jerseyMatched -> 6
          else -> 5
        }
        if (totalScore >= minRequired) {
          candidateEdges += ScoredCandidate(
            espnIdx = espnIdx,
            s365Idx = s365Idx,
            score = totalScore,
            reliableIdMatch = false,
          )
        }
      }
    }

    // Bidirectional ambiguity check: reject any ESPN player with close competing 365Scores candidates
    // AND any 365Scores player with close competing ESPN candidates (unless uniquely resolved by reliable ID).
    val ambiguousEspn = HashSet<Int>()
    for ((espnIdx, edges) in candidateEdges.groupBy { it.espnIdx }) {
      val sorted = edges.sortedWith(
        compareByDescending<ScoredCandidate> { it.reliableIdMatch }
          .thenByDescending { it.score },
      )
      val best = sorted[0]
      val second = sorted.getOrNull(1)
      if (!best.reliableIdMatch && second != null && (best.score - second.score) < 2) {
        ambiguousEspn += espnIdx
      }
    }

    val ambiguousS365 = HashSet<Int>()
    for ((s365Idx, edges) in candidateEdges.groupBy { it.s365Idx }) {
      val sorted = edges.sortedWith(
        compareByDescending<ScoredCandidate> { it.reliableIdMatch }
          .thenByDescending { it.score },
      )
      val best = sorted[0]
      val second = sorted.getOrNull(1)
      if (!best.reliableIdMatch && second != null && (best.score - second.score) < 2) {
        ambiguousS365 += s365Idx
      }
    }

    val filteredEdges = candidateEdges.filter { edge ->
      if (edge.reliableIdMatch) true
      else edge.espnIdx !in ambiguousEspn && edge.s365Idx !in ambiguousS365
    }

    // Strict 1-to-1 assignment by highest confidence; one 365Scores member never enriches two ESPN players.
    val assignedEspnToS365 = HashMap<Int, Int>()
    val usedS365 = HashSet<Int>()
    for (candidate in filteredEdges.sortedWith(
      compareByDescending<ScoredCandidate> { it.reliableIdMatch }
        .thenByDescending { it.score },
    )) {
      if (candidate.espnIdx in assignedEspnToS365 || candidate.s365Idx in usedS365) continue
      assignedEspnToS365[candidate.espnIdx] = candidate.s365Idx
      usedS365 += candidate.s365Idx
    }

    return espnSources.mapIndexed { idx, src ->
      val player = src.player
      val s365Idx = assignedEspnToS365[idx] ?: return@mapIndexed player
      val (matchedMember, matchedRoot) = validCandidates[s365Idx]
      val arabicRootName = matchedRoot.name?.trim()?.takeIf { candidate ->
        candidate.isNotBlank() && candidate.any { ch -> ch in '\u0600'..'\u06FF' }
      }
      val resolvedName = arabicRootName ?: player.name
      if (player.isStarter && needsPosEnrichment) {
        val posName = matchedMember.formation?.shortName ?: player.positionName
        val fp = if (player.formationPlace > 0) player.formationPlace else (matchedMember.yardFormation?.fieldPosition ?: 0)
        player.copy(
          name = resolvedName,
          position = posName.ifBlank { player.position },
          positionName = posName.ifBlank { player.positionName },
          formationPlace = fp,
        )
      } else if (resolvedName != player.name) {
        player.copy(name = resolvedName)
      } else {
        player
      }
    }
  }

  private fun parseValidJersey(raw: String): Int? =
    raw.trim().toIntOrNull()?.takeIf { it > 0 }

  private fun computePlayerNameMatchScore(
    espnRawName: String,
    espnArabicName: String,
    s365Name: String?,
    s365ShortName: String?,
    s365UrlSlug: String?,
  ): Int {
    val latinScore = maxOf(
      compareNormalizedNames(
        normalizePersonLatinToken(espnRawName),
        normalizePersonLatinToken(s365UrlSlug?.replace('-', ' ').orEmpty()),
      ),
      compareNormalizedNames(
        normalizePersonLatinToken(espnRawName),
        normalizePersonLatinToken(s365ShortName.orEmpty()),
      ),
      compareNormalizedNames(
        normalizePersonLatinToken(espnRawName),
        normalizePersonLatinToken(s365Name.orEmpty()),
      ),
    )
    val arabicScore = maxOf(
      compareNormalizedNames(
        normalizePersonArabicToken(espnArabicName),
        normalizePersonArabicToken(s365Name.orEmpty()),
      ),
      compareNormalizedNames(
        normalizePersonArabicToken(espnArabicName),
        normalizePersonArabicToken(s365ShortName.orEmpty()),
      ),
    )
    return maxOf(latinScore, arabicScore)
  }

  private fun normalizePersonLatinToken(raw: String): String {
    if (raw.isBlank() || raw.any { it in '\u0600'..'\u06FF' }) return ""
    return Normalizer.normalize(raw, Normalizer.Form.NFD)
      .replace(DIACRITICS_REGEX, "")
      .lowercase(Locale.US)
      .replace(NON_ALNUM_SPACE_REGEX, " ")
      .replace(WHITESPACE_REGEX, " ")
      .trim()
  }

  private fun normalizePersonArabicToken(raw: String): String {
    if (raw.isBlank() || raw.none { it in '\u0600'..'\u06FF' }) return ""
    return raw.trim()
      .replace('أ', 'ا')
      .replace('إ', 'ا')
      .replace('آ', 'ا')
      .replace('ة', 'ه')
      .replace('ى', 'ي')
      .replace(ARABIC_TASHKEEL_REGEX, "")
      .replace(PUNCTUATION_SPACE_REGEX, " ")
      .replace(WHITESPACE_REGEX, " ")
      .trim()
  }

  private fun compareNormalizedNames(a: String, b: String): Int {
    if (a.isBlank() || b.isBlank()) return 0
    if (a == b) return 6
    val aTokens = a.split(' ').filter { it.isNotEmpty() }
    val bTokens = b.split(' ').filter { it.isNotEmpty() }
    if (aTokens.isEmpty() || bTokens.isEmpty()) return 0

    // Never match a mononym/surname-only string against a multi-token full name.
    val aLast = aTokens.last()
    val bLast = bTokens.last()
    val aFirst = aTokens.first()
    val bFirst = bTokens.first()
    val lastExact = aLast.length >= 3 && aLast == bLast
    val firstMatches = (aFirst.length >= 2 && bFirst.length >= 2 && aFirst == bFirst) ||
      (aTokens.size > 1 && bTokens.size > 1 && aFirst.first() == bFirst.first())

    if (aTokens.size >= 2 && bTokens.size >= 2 && lastExact && firstMatches) return 5

    val aSig = aTokens.filter { it.length >= 3 }.toSet()
    val bSig = bTokens.filter { it.length >= 3 }.toSet()
    if (aSig.size >= 2 && bSig.size >= 2) {
      val overlap = aSig.intersect(bSig).size
      if (overlap >= 2 && overlap == minOf(aSig.size, bSig.size)) return 5
      if (overlap >= 2) return 4
    }

    // Allow high full-name spelling similarity only when structure/first-name agrees (never surname-only).
    val fullSim = normalizedSimilarity(a, b)
    if (fullSim >= 0.88 && minOf(a.length, b.length) >= 6 &&
      aTokens.size == bTokens.size && (aTokens.size == 1 || firstMatches)
    ) {
      return 4
    }
    return 0
  }

  private fun normalizedSimilarity(a: String, b: String): Double {
    val maxLen = maxOf(a.length, b.length)
    if (maxLen == 0) return 0.0
    return (maxLen - levenshteinDistance(a, b)).toDouble() / maxLen.toDouble()
  }

  private fun levenshteinDistance(a: String, b: String): Int {
    if (a == b) return 0
    if (a.isEmpty()) return b.length
    if (b.isEmpty()) return a.length
    val prev = IntArray(b.length + 1) { it }
    val curr = IntArray(b.length + 1)
    for (i in a.indices) {
      curr[0] = i + 1
      for (j in b.indices) {
        val cost = if (a[i] == b[j]) 0 else 1
        curr[j + 1] = minOf(
          curr[j] + 1,
          prev[j + 1] + 1,
          prev[j] + cost,
        )
      }
      curr.copyInto(prev)
    }
    return prev[b.length]
  }

  private fun resolveLineupStatus(
    matchStatus: MatchStatus,
    matchEpochMillis: Long,
    homeRoster: EspnRosterDto?,
    awayRoster: EspnRosterDto?,
    s365HomeComp: Scores365CompetitorDto?,
    s365AwayComp: Scores365CompetitorDto?,
    homeLineup: List<MatchLineupPlayer>,
    awayLineup: List<MatchLineupPlayer>,
    nowMs: Long = clock(),
  ): LineupStatus {
    val hasStarters = homeLineup.any { it.isStarter } || awayLineup.any { it.isStarter }
    val hasAnyLineup = homeLineup.isNotEmpty() || awayLineup.isNotEmpty()
    if (!hasAnyLineup) return LineupStatus.NONE

    if (matchStatus == MatchStatus.LIVE || matchStatus == MatchStatus.FINISHED) {
      return if (hasStarters) LineupStatus.OFFICIAL else LineupStatus.PROBABLE
    }

    // Official lineups are only published roughly 60 minutes before kickoff.
    val isWithinOfficialWindow = matchEpochMillis > 0L && (matchEpochMillis - nowMs) <= OFFICIAL_LINEUP_WINDOW_MS
    if (!isWithinOfficialWindow) {
      return LineupStatus.PROBABLE
    }

    val espnHasStarters = homeRoster?.roster.orEmpty().any { it.starter == true } ||
      awayRoster?.roster.orEmpty().any { it.starter == true }
    if (espnHasStarters) return LineupStatus.OFFICIAL

    val statusTexts = listOfNotNull(
      s365HomeComp?.lineups?.status,
      s365AwayComp?.lineups?.status,
    ).map { it.trim().lowercase(Locale.US) }

    val explicitlyProbable = statusTexts.any { s ->
      s.contains("probable") ||
        s.contains("expected") ||
        s.contains("unconfirmed") ||
        s.contains("projected") ||
        s.contains("predicted") ||
        s.contains("متوقع") ||
        s.contains("محتمل") ||
        s.contains("غير مؤكد")
    }
    val explicitlyOfficial = statusTexts.any { s ->
      s.contains("confirmed") ||
        s.contains("official") ||
        s.contains("starting") ||
        s.contains("رسمي") ||
        s.contains("مؤكد") ||
        s.contains("أساسي")
    }

    return when {
      explicitlyOfficial && hasStarters -> LineupStatus.OFFICIAL
      explicitlyProbable -> LineupStatus.PROBABLE
      else -> LineupStatus.PROBABLE
    }
  }

  private fun translatePositionShort(raw: String?): String {
    val upper = raw?.trim()?.uppercase().orEmpty()
    return when {
      upper.isBlank() || upper == "SUB" || upper.contains("SUBSTIT") || upper == "S" -> ""
      upper == "G" || upper == "GK" || upper.contains("GOALKEEPER") || upper.contains("حارس") -> "حارس"
      upper.startsWith("D") || upper.contains("BACK") || upper.contains("DEFEND") || upper.contains("دفاع") -> "دفاع"
      upper.startsWith("M") || upper.contains("MID") || upper.contains("وسط") -> "وسط"
      upper in setOf("F", "FW", "CF", "ST", "SS", "LF", "RF", "LW", "RW") ||
        upper.startsWith("F-") ||
        upper.startsWith("AM") ||
        upper.contains("FORW") ||
        upper.contains("STRIK") ||
        upper.contains("ATTACK") ||
        upper.contains("WING") ||
        upper.contains("هجوم") ||
        upper.contains("مهاجم") -> "هجوم"
      else -> ""
    }
  }

  private fun statusOrder(status: MatchStatus): Int = when (status) {
    MatchStatus.LIVE -> 0
    MatchStatus.SUSPENDED -> 1
    MatchStatus.UPCOMING -> 2
    MatchStatus.FINISHED -> 3
    MatchStatus.POSTPONED -> 4
    MatchStatus.ABANDONED -> 5
    MatchStatus.CANCELED -> 6
    MatchStatus.UNKNOWN -> 7
  }

  private fun parseIsoMillis(isoString: String): Long {
    val trimmed = isoString.trim()
    if (trimmed.isEmpty()) return 0L
    fastParseIsoMillis(trimmed)?.let { return it }
    if (trimmed.endsWith('Z')) {
      for (sdf in ISO_PARSERS.get()!!) {
        try {
          sdf.parse(trimmed)?.let { return it.time }
        } catch (_: Exception) {
        }
      }
    } else {
      for (sdf in OFFSET_ISO_PARSERS.get()!!) {
        try {
          sdf.parse(trimmed)?.let { return it.time }
        } catch (_: Exception) {
        }
      }
    }
    if (trimmed.length == 10) {
      try {
        UTC_DATE_ONLY_FORMAT.get()!!.parse(trimmed)?.let { return it.time }
      } catch (_: Exception) {
      }
    }
    return 0L
  }

  private fun fastParseIsoMillis(s: String): Long? {
    val len = s.length
    if (len < 10 || s[4] != '-' || s[7] != '-') return null
    val year = parseDigits(s, 0, 4) ?: return null
    val month = parseDigits(s, 5, 2) ?: return null
    val day = parseDigits(s, 8, 2) ?: return null
    if (month !in 1..12 || day !in 1..31) return null

    if (len == 10) {
      return utcFieldsToMillis(year, month, day, 0, 0, 0, 0)
    }
    if (len < 17 || (s[10] != 'T' && s[10] != 't') || s[13] != ':') return null
    val hour = parseDigits(s, 11, 2) ?: return null
    val minute = parseDigits(s, 14, 2) ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null

    var idx = 16
    var second = 0
    if (idx + 3 <= len && s[idx] == ':') {
      second = parseDigits(s, idx + 1, 2) ?: return null
      if (second !in 0..59) return null
      idx += 3
    }

    var millis = 0
    if (idx < len && s[idx] == '.') {
      idx++
      var weight = 100
      var digitCount = 0
      while (idx < len && s[idx] in '0'..'9') {
        if (weight > 0) {
          millis += (s[idx] - '0') * weight
          weight /= 10
        }
        digitCount++
        idx++
      }
      if (digitCount == 0) return null
    }

    if (idx >= len) return null
    val tzOffsetMs = when (val tzChar = s[idx]) {
      'Z', 'z' -> if (idx == len - 1) 0L else return null
      '+', '-' -> {
        val sign = if (tzChar == '+') 1L else -1L
        val rem = len - (idx + 1)
        when (rem) {
          5 -> if (s[idx + 3] == ':') {
            val oh = parseDigits(s, idx + 1, 2) ?: return null
            val om = parseDigits(s, idx + 4, 2) ?: return null
            sign * (oh * 60L + om) * 60_000L
          } else {
            return null
          }
          4 -> {
            val oh = parseDigits(s, idx + 1, 2) ?: return null
            val om = parseDigits(s, idx + 3, 2) ?: return null
            sign * (oh * 60L + om) * 60_000L
          }
          2 -> {
            val oh = parseDigits(s, idx + 1, 2) ?: return null
            sign * oh * 3_600_000L
          }
          else -> return null
        }
      }
      else -> return null
    }

    return utcFieldsToMillis(year, month, day, hour, minute, second, millis) - tzOffsetMs
  }

  private fun parseDigits(s: String, start: Int, count: Int): Int? {
    if (start + count > s.length) return null
    var value = 0
    for (i in start until start + count) {
      val ch = s[i]
      if (ch !in '0'..'9') return null
      value = value * 10 + (ch - '0')
    }
    return value
  }

  private fun utcFieldsToMillis(
    year: Int,
    month: Int,
    day: Int,
    hour: Int,
    minute: Int,
    second: Int,
    millis: Int,
  ): Long {
    val cal = UTC_CALENDAR.get()!!
    cal.clear()
    cal.set(year, month - 1, day, hour, minute, second)
    cal.set(Calendar.MILLISECOND, millis)
    return cal.timeInMillis
  }

  private fun formatLocalTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return "--:--"
    val cal = MAKKAH_CALENDAR.get()!!.apply { timeInMillis = epochMillis }
    val rawHour = cal.get(Calendar.HOUR)
    val hour12 = if (rawHour == 0) 12 else rawHour
    val minute = cal.get(Calendar.MINUTE)
    val period = if (cal.get(Calendar.AM_PM) == Calendar.AM) "صباحاً" else "مساءً"
    return if (minute < 10) "$hour12:0$minute $period" else "$hour12:$minute $period"
  }

  private fun resolveTeamLogo(team: com.example.data.remote.EspnTeamDto?): String? {
    val rawUrl = team?.logo?.takeIf { it.isNotBlank() }?.let(::normalizeImageUrl)
      ?: pickBestLogo(team?.logos)
      ?: team?.id?.trim()?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.let {
        "https://a.espncdn.com/i/teamlogos/soccer/500/$it.png"
      }
    return normalizeImageUrl(rawUrl)
  }

  private fun pickBestLogo(logos: List<com.example.data.remote.EspnLogoDto>?): String? {
    if (logos.isNullOrEmpty()) return null
    val defaultLogo = logos.firstOrNull { logo ->
      !logo.href.isNullOrBlank() && (logo.rel.isNullOrEmpty() || "default" in logo.rel)
    }?.href
    val anyLogo = logos.firstOrNull { !it.href.isNullOrBlank() }?.href
    return normalizeImageUrl(defaultLogo ?: anyLogo)
  }

  private fun buildLeagueCdnLogo(leagueId: String): String? {
    if (leagueId.isBlank() || !leagueId.all(Char::isDigit)) return null
    return "https://a.espncdn.com/i/leaguelogos/soccer/500/$leagueId.png"
  }

  private fun normalizeImageUrl(url: String?): String? {
    val trimmed = url?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return when {
      trimmed.startsWith("//") -> "https:$trimmed"
      trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
      trimmed.startsWith("/i/") -> "https://a.espncdn.com$trimmed"
      else -> trimmed
    }
  }

  private fun canonicalLeagueQuerySlug(rawSlug: String): String {
    val trimmed = rawSlug.trim()
    if (trimmed.isBlank()) return "all"
    val canonical = LeagueCatalog.canonicalSlugOrSelf(trimmed)
    return canonical.ifBlank { trimmed }
  }

  private data class LinkLeagueHint(
    val slug: String? = null,
    val espnId: String? = null,
    val nameSlug: String? = null,
  )

  private fun isOrphanAllSlug(slug: String?): Boolean {
    val clean = slug?.trim()?.lowercase().orEmpty()
    return clean.isBlank() ||
      clean == "all" ||
      LeagueCatalog.isStageSlug(clean)
  }

  private fun isGenericLeagueSlug(slug: String?): Boolean {
    val clean = slug?.trim()?.lowercase().orEmpty()
    return clean.isBlank() ||
      clean == "all" ||
      clean.startsWith("espn.") ||
      LeagueCatalog.isStageSlug(clean)
  }

  private fun isGenericAllLeagueDto(dto: EspnLeagueDto): Boolean {
    val slug = dto.slug?.trim()?.lowercase().orEmpty()
    val name = dto.name?.trim()?.lowercase().orEmpty()
    val id = dto.id?.trim().orEmpty()
    if (slug == "all") {
      // Only treat "all" as generic when it lacks a specific tournament name (e.g. "Soccer" / empty)
      return name.isBlank() || name == "soccer" || name == "all"
    }
    return (name == "soccer" && slug.isBlank()) || id == "0" || (id == "46" && name == "soccer")
  }

  private fun firstCleanLeagueText(vararg candidates: String?): String? {
    return candidates.firstNotNullOfOrNull { raw ->
      val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return@firstNotNullOfOrNull null
      val lower = trimmed.lowercase()
      if (lower == "all" || lower == "soccer" || LeagueCatalog.isStageSlug(trimmed)) {
        null
      } else {
        trimmed
      }
    }
  }

  private fun deriveSlugFromCleanLeagueName(cleanName: String?): String? {
    val clean = cleanName?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val lower = clean.lowercase(Locale.US)
    if (lower == "all" || lower == "soccer" || LeagueCatalog.isStageSlug(lower)) return null
    val slug = lower
      .replace(NON_ALNUM_SPACE_REGEX, " ")
      .trim()
      .replace(WHITESPACE_REGEX, "-")
    return slug.takeIf { it.length >= 3 }?.let { "league.$it" }
  }

  private enum class FreshnessDecision {
    INCOMING_FRESHER,
    EXISTING_FRESHER,
    INDETERMINATE,
  }

  private fun effectiveFetchedAtMs(match: MatchItem): Long = when {
    match.fetchedAtMs > 0L -> match.fetchedAtMs
    match.status == MatchStatus.LIVE && match.clockFetchedAtMs > 0L -> match.clockFetchedAtMs
    else -> 0L
  }

  private fun statusAllowsScore(status: MatchStatus): Boolean =
    status != MatchStatus.UPCOMING &&
      status != MatchStatus.POSTPONED &&
      status != MatchStatus.CANCELED

  private fun hasCompleteScore(match: MatchItem): Boolean =
    match.homeTeam.score != null && match.awayTeam.score != null

  internal fun mergeMatchItem(
    existing: MatchItem,
    incoming: MatchItem,
  ): MatchItem {
    val existingSpecific = !isGenericLeagueSlug(existing.leagueSlug)
    val incomingSpecific = !isGenericLeagueSlug(incoming.leagueSlug)

    // 1. Choose primary match state strictly by explicit freshness evidence (never status rank or arrival order).
    val decision = resolveMatchFreshness(existing = existing, incoming = incoming)
    val incomingIsFresher = decision == FreshnessDecision.INCOMING_FRESHER
    val primary = if (incomingIsFresher) incoming else existing
    val secondary = if (incomingIsFresher) existing else incoming

    // 2. Choose league metadata independently by specificity (never downgrade to "all" / stage / espn.*).
    val leagueSource = when {
      existingSpecific && !incomingSpecific -> existing
      !existingSpecific && incomingSpecific -> incoming
      else -> primary
    }

    // 3. Enforce atomic score pair integrity & prevent stale scores leaking into non-scored statuses.
    val primaryAllowsScore = statusAllowsScore(primary.status)
    val useSecondaryScorePair = primaryAllowsScore &&
      !hasCompleteScore(primary) &&
      statusAllowsScore(secondary.status) &&
      hasCompleteScore(secondary)

    val mergedHome = mergeTeamInfo(
      primary = primary.homeTeam,
      secondary = secondary.homeTeam,
      primaryAllowsScore = primaryAllowsScore,
      useSecondaryScorePair = useSecondaryScorePair,
    )
    val mergedAway = mergeTeamInfo(
      primary = primary.awayTeam,
      secondary = secondary.awayTeam,
      primaryAllowsScore = primaryAllowsScore,
      useSecondaryScorePair = useSecondaryScorePair,
    )

    val mergedLeagueLogo = leagueSource.leagueLogoUrl?.takeIf { it.isNotBlank() }
      ?: primary.leagueLogoUrl?.takeIf { it.isNotBlank() }
      ?: secondary.leagueLogoUrl?.takeIf { it.isNotBlank() }

    val mergedKickoff = primary.kickoffTimeFormatted.takeIf { it.isNotBlank() && it != "--:--" }
      ?: secondary.kickoffTimeFormatted.takeIf { it.isNotBlank() && it != "--:--" }
      ?: primary.kickoffTimeFormatted

    val mergedEvents = when {
      !primaryAllowsScore -> emptyList()
      primary.keyEvents.isEmpty() && primary.status == secondary.status -> secondary.keyEvents
      decision == FreshnessDecision.INDETERMINATE &&
        primary.status == secondary.status &&
        secondary.keyEvents.size > primary.keyEvents.size -> secondary.keyEvents
      else -> primary.keyEvents
    }

    val mergedMinuteDisplay = when {
      primary.minuteDisplay.isNotBlank() && primary.minuteDisplay != "مباشر" -> primary.minuteDisplay
      secondary.minuteDisplay.isNotBlank() && primary.status == secondary.status -> secondary.minuteDisplay
      else -> primary.minuteDisplay.ifBlank { secondary.minuteDisplay }
    }

    // Keep liveClockSeconds and clockFetchedAtMs strictly paired from the same LIVE source.
    val (mergedLiveClockSeconds, mergedClockFetchedAtMs) = if (primary.status == MatchStatus.LIVE) {
      when {
        primary.liveClockSeconds != null -> primary.liveClockSeconds to primary.clockFetchedAtMs
        secondary.status == MatchStatus.LIVE && secondary.liveClockSeconds != null ->
          secondary.liveClockSeconds to secondary.clockFetchedAtMs
        else -> null to primary.clockFetchedAtMs
      }
    } else {
      null to 0L
    }

    return primary.copy(
      id = existing.id,
      leagueSlug = leagueSource.leagueSlug,
      leagueName = leagueSource.leagueName.ifBlank { primary.leagueName }.ifBlank { secondary.leagueName },
      leagueArabicName = leagueSource.leagueArabicName.ifBlank { primary.leagueArabicName }.ifBlank { secondary.leagueArabicName },
      leagueLogoUrl = mergedLeagueLogo,
      dateIso = primary.dateIso.ifBlank { secondary.dateIso },
      epochMillis = if (primary.epochMillis > 0L) primary.epochMillis else secondary.epochMillis,
      kickoffTimeFormatted = mergedKickoff,
      statusCode = primary.statusCode.ifBlank { secondary.statusCode },
      minuteDisplay = mergedMinuteDisplay,
      venueName = primary.venueName?.takeIf { it.isNotBlank() } ?: secondary.venueName,
      venueCity = primary.venueCity?.takeIf { it.isNotBlank() } ?: secondary.venueCity,
      homeTeam = mergedHome,
      awayTeam = mergedAway,
      keyEvents = mergedEvents,
      liveClockSeconds = mergedLiveClockSeconds,
      clockFetchedAtMs = mergedClockFetchedAtMs,
      fetchedAtMs = primary.fetchedAtMs,
    )
  }

  private fun resolveMatchFreshness(existing: MatchItem, incoming: MatchItem): FreshnessDecision {
    // 1. Reliable fetch timestamp ALWAYS wins across all statuses (even if live clock rolled back or status changed).
    val existingTs = effectiveFetchedAtMs(existing)
    val incomingTs = effectiveFetchedAtMs(incoming)
    if (existingTs > 0L && incomingTs > 0L && existingTs != incomingTs) {
      return if (incomingTs > existingTs) {
        FreshnessDecision.INCOMING_FRESHER
      } else {
        FreshnessDecision.EXISTING_FRESHER
      }
    }

    // 2. Without differing fetch timestamps, compare live clock progression only when BOTH are LIVE.
    if (existing.status == MatchStatus.LIVE && incoming.status == MatchStatus.LIVE) {
      val existingClock = existing.liveClockSeconds
      val incomingClock = incoming.liveClockSeconds
      if (existingClock != null && incomingClock != null && existingClock != incomingClock) {
        return if (incomingClock > existingClock) {
          FreshnessDecision.INCOMING_FRESHER
        } else {
          FreshnessDecision.EXISTING_FRESHER
        }
      }
      val existingMin = parseNumericMinuteOrNull(existing.minuteDisplay)
      val incomingMin = parseNumericMinuteOrNull(incoming.minuteDisplay)
      if (existingMin != null && incomingMin != null && existingMin != incomingMin) {
        return if (incomingMin > existingMin) {
          FreshnessDecision.INCOMING_FRESHER
        } else {
          FreshnessDecision.EXISTING_FRESHER
        }
      }
    }

    // 3. Do NOT guess freshness from status rank, score presence, event count, or arrival order.
    return FreshnessDecision.INDETERMINATE
  }

  private fun parseNumericMinuteOrNull(display: String): Int? {
    val m = CLOCK_SORT_REGEX.find(display) ?: return null
    val base = m.groupValues[1].toIntOrNull() ?: return null
    val extra = m.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
    return base * 100 + extra
  }

  private fun mergeTeamInfo(
    primary: TeamInfo,
    secondary: TeamInfo,
    primaryAllowsScore: Boolean,
    useSecondaryScorePair: Boolean,
  ): TeamInfo {
    val resolvedScore = when {
      !primaryAllowsScore -> null
      useSecondaryScorePair -> secondary.score
      else -> primary.score
    }
    val resolvedWinner = when {
      !primaryAllowsScore -> false
      useSecondaryScorePair -> secondary.isWinner
      else -> primary.isWinner
    }
    return primary.copy(
      id = primary.id.ifBlank { secondary.id },
      name = primary.name.ifBlank { secondary.name },
      arabicName = primary.arabicName.ifBlank { secondary.arabicName },
      abbreviation = primary.abbreviation.ifBlank { secondary.abbreviation },
      logoUrl = primary.logoUrl?.takeIf { it.isNotBlank() } ?: secondary.logoUrl,
      score = resolvedScore,
      isWinner = resolvedWinner,
      record = primary.record?.takeIf { it.isNotBlank() } ?: secondary.record,
    )
  }

  private fun mergeMatchIntoConcurrentMap(
    target: ConcurrentHashMap<String, MatchItem>,
    incoming: MatchItem,
  ): MatchItem = target.compute(incoming.id) { _, existing ->
    if (existing == null) {
      incoming
    } else {
      val merged = mergeMatchItem(existing = existing, incoming = incoming)
      val liveClockCompatible = merged.status != MatchStatus.LIVE ||
        merged.liveClockSeconds == null ||
        merged.liveClockSeconds == incoming.liveClockSeconds
      if (effectiveFetchedAtMs(existing) <= 0L &&
        effectiveFetchedAtMs(incoming) > 0L &&
        effectiveFetchedAtMs(merged) <= 0L &&
        merged.status == incoming.status &&
        merged.homeTeam.score == incoming.homeTeam.score &&
        merged.awayTeam.score == incoming.awayTeam.score &&
        liveClockCompatible
      ) {
        val clockMatchesIncoming = merged.status == MatchStatus.LIVE &&
          merged.liveClockSeconds != null &&
          merged.liveClockSeconds == incoming.liveClockSeconds &&
          (existing.liveClockSeconds == null || existing.minuteDisplay == incoming.minuteDisplay)
        val pairedClockFetchedAtMs = when {
          merged.status != MatchStatus.LIVE -> 0L
          clockMatchesIncoming -> incoming.clockFetchedAtMs
          else -> merged.clockFetchedAtMs
        }
        merged.copy(
          fetchedAtMs = incoming.fetchedAtMs,
          clockFetchedAtMs = pairedClockFetchedAtMs,
        )
      } else {
        merged
      }
    }
  }!!

  private fun mergeMatchPreservingLeague(
    target: MutableMap<String, MatchItem>,
    incoming: MatchItem,
  ) {
    val existing = target[incoming.id]
    target[incoming.id] = if (existing == null) {
      incoming
    } else {
      mergeMatchItem(existing = existing, incoming = incoming)
    }
  }

  private suspend fun resolveUnresolvedLeaguesViaSummary(
    matches: List<MatchItem>,
  ): List<MatchItem> {
    val unresolvedCandidates = matches.filter { match ->
      match.leagueSlug == "all" ||
        (match.leagueSlug.startsWith("espn.") && match.leagueName == match.leagueSlug)
    }
    if (unresolvedCandidates.isEmpty()) return matches

    val resolvedByKey = LinkedHashMap<String, EspnLeagueDto?>()
    val pendingProbes = LinkedHashMap<String, MatchItem>()

    val prioritizedCandidates = unresolvedCandidates.sortedWith(
      compareBy<MatchItem> { if (it.leagueSlug == "all") 0 else 1 }
        .thenBy { if (it.status == MatchStatus.LIVE) 0 else 1 },
    )

    for (match in prioritizedCandidates) {
      val key = if (match.leagueSlug.startsWith("espn.")) match.leagueSlug else "ev:${match.id}"
      val cachedDto = resolvedEspnLeagueCache[key]
      if (cachedDto != null) {
        resolvedByKey[key] = cachedDto
      } else if (key !in probedEmptyEspnLeagues && key !in pendingProbes && pendingProbes.size < 3) {
        pendingProbes[key] = match
      }
    }

    if (pendingProbes.isNotEmpty()) {
      val summarySemaphore = Semaphore(3)
      val probedResults = coroutineScope {
        pendingProbes.entries.map { (key, sample) ->
          async {
            summarySemaphore.withPermit {
              val summary = withTimeoutOrNull(1_400L) {
                runNetworkCatching { fetchMatchSummaryPayload(league = "all", eventId = sample.id).data }.getOrNull()
              }
              val headerLeague = summary?.header?.league?.takeIf { !isGenericAllLeagueDto(it) }
              if (headerLeague != null) {
                resolvedEspnLeagueCache[key] = headerLeague
              } else if (key.startsWith("espn.")) {
                probedEmptyEspnLeagues.add(key)
              }
              key to headerLeague
            }
          }
        }.awaitAll()
      }
      probedResults.forEach { (key, dto) ->
        resolvedByKey[key] = dto
      }
    }

    if (resolvedByKey.values.all { it == null }) return matches

    return matches.map { match ->
      val key = if (match.leagueSlug.startsWith("espn.")) match.leagueSlug else "ev:${match.id}"
      val headerLeague = resolvedByKey[key] ?: return@map match
      val rawLeagueName = firstCleanLeagueText(
        headerLeague.name,
        headerLeague.shortName,
        headerLeague.midsizeName,
      )
      val resolvedSlug = headerLeague.slug?.takeIf {
        it.isNotBlank() && it != "all" && !LeagueCatalog.isStageSlug(it)
      }
        ?: headerLeague.id?.takeIf { it != "0" && it != "46" }?.let { LeagueCatalog.slugByEspnId(it) }
        ?: LeagueCatalog.canonicalSlugFromName(rawLeagueName)
        ?: headerLeague.id?.takeIf { it != "0" && it != "46" }?.let { "espn.$it" }
        ?: deriveSlugFromCleanLeagueName(rawLeagueName?.let(ArabicFootballTranslator::cleanLeagueSourceName))
        ?: match.leagueSlug

      val canonicalSlug = LeagueCatalog.canonicalSlugOrSelf(resolvedSlug).ifBlank { match.leagueSlug }
      val cleanedName = rawLeagueName?.let(ArabicFootballTranslator::cleanLeagueSourceName)
        ?.takeIf { it.isNotBlank() && !LeagueCatalog.isStageSlug(it) }
        ?: canonicalSlug
      val lookupName = rawLeagueName ?: canonicalSlug
      val logoUrl = pickBestLogo(headerLeague.logos)
        ?.also { rememberLearnedLeagueLogo(canonicalSlug, it) }
        ?: headerLeague.id?.takeIf { it != "0" && it != "46" }?.let(::buildLeagueCdnLogo)
        ?: LeagueCatalog.fallbackLeagueLogoUrl(canonicalSlug)
        ?: match.leagueLogoUrl

      match.copy(
        leagueSlug = canonicalSlug,
        leagueName = cleanedName,
        leagueArabicName = LeagueCatalog.arabicLeagueName(canonicalSlug, lookupName),
        leagueLogoUrl = logoUrl,
      )
    }
  }

  private fun extractLeagueIdFromUid(uid: String?): String? {
    if (uid.isNullOrBlank()) return null
    return UID_LEAGUE_REGEX.find(uid)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
  }

  private fun extractLeagueHintFromLinks(links: List<EspnLinkDto>?): LinkLeagueHint {
    if (links.isNullOrEmpty()) return LinkLeagueHint()
    var slug: String? = null
    var espnId: String? = null
    var nameSlug: String? = null
    for (link in links) {
      val href = link.href.orEmpty()
      if (slug == null && href.isNotEmpty()) {
        val candidate = LINK_LEAGUE_SLUG_REGEX.find(href)?.groupValues?.getOrNull(1)?.trim()
        if (!candidate.isNullOrEmpty() && candidate != "all" && !LeagueCatalog.isStageSlug(candidate)) {
          slug = candidate
        }
      }
      if (espnId == null && href.isNotEmpty()) {
        val candidateId = LINK_LEAGUE_ID_REGEX.find(href)?.groupValues?.getOrNull(1)?.trim()
        if (!candidateId.isNullOrEmpty()) {
          espnId = candidateId
        }
      }
      if (nameSlug == null) {
        nameSlug = LeagueCatalog.canonicalSlugFromName(link.text)
          ?: LeagueCatalog.canonicalSlugFromName(link.shortText)
      }
    }
    return LinkLeagueHint(slug = slug, espnId = espnId, nameSlug = nameSlug)
  }

  private fun formatArabicSeasonLabel(rawSeasonLabel: String?, leagueSlug: String): String? {
    val trimmed = rawSeasonLabel?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val hasLatin = trimmed.any { it in 'a'..'z' || it in 'A'..'Z' }
    if (!hasLatin) return trimmed
    val yearMatch = SEASON_YEAR_PREFIX_REGEX.find(trimmed)
    val yearPrefix = yearMatch?.value?.trim()
    val strippedName = trimmed.replace(SEASON_YEAR_PREFIX_REGEX, "").trim()
    val translatedRest = if (strippedName.isNotEmpty()) {
      LeagueCatalog.arabicLeagueName(leagueSlug, strippedName)
    } else {
      ""
    }
    return listOfNotNull(yearPrefix, translatedRest.takeIf { it.isNotBlank() })
      .joinToString(" • ")
      .ifBlank { trimmed }
  }

  private inline fun <T> runNetworkCatching(block: () -> T): Result<T> =
    try {
      Result.success(block())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }

  private companion object {
    const val OFFICIAL_LINEUP_WINDOW_MS = 60 * 60_000L
    val SEASON_MONTH_REGEX = Regex("(\\d{4})-(\\d{2})")
    val SEASON_DAY_REGEX = Regex("(\\d{4})-(\\d{2})-(\\d{2})")
    val SEASON_YEAR_PREFIX_REGEX = Regex("^\\d{4}(?:-\\d{2,4})?\\s+")
    val UID_LEAGUE_REGEX = Regex("~l:(\\d+)")
    val LINK_LEAGUE_SLUG_REGEX = Regex(
      "/soccer/(?:league|scoreboard|standings|schedule|stats|teams|table|results|fixtures)/_/(?:name|league)/([^/?#]+)",
      RegexOption.IGNORE_CASE,
    )
    val LINK_LEAGUE_ID_REGEX = Regex(
      "/soccer/(?:league|scoreboard|standings|schedule|stats|table|results|fixtures)/_/id/(\\d+)",
      RegexOption.IGNORE_CASE,
    )
    val CLOCK_PERIOD_REGEX = Regex("(\\d+)")
    val CLOCK_SORT_REGEX = Regex("(\\d+)(?:\\s*\\+\\s*(\\d+))?")
    val ROUND_DIGITS_REGEX = Regex("(?:matchweek|matchday|week|round)\\s*(\\d+)", RegexOption.IGNORE_CASE)
    val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    val ARABIC_TASHKEEL_REGEX = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u0640]")
    val PUNCTUATION_SPACE_REGEX = Regex("[.,'\"\\-_/()]+")
    val NON_ALNUM_SPACE_REGEX = Regex("[^a-z0-9\\s]")
    val WHITESPACE_REGEX = Regex("\\s+")
    val TEAM_STOP_WORDS = setOf("fc", "cf", "sc", "ac", "afc", "club", "de", "the", "utd")

    val UTC_TZ: TimeZone = TimeZone.getTimeZone("UTC")

    val UTC_CALENDAR: ThreadLocal<Calendar> = ThreadLocal.withInitial {
      Calendar.getInstance(UTC_TZ)
    }

    val ISO_PARSERS: ThreadLocal<List<SimpleDateFormat>> = ThreadLocal.withInitial {
      listOf(
        "yyyy-MM-dd'T'HH:mm'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
      ).map { pattern ->
        SimpleDateFormat(pattern, Locale.US).apply { timeZone = UTC_TZ }
      }
    }

    val OFFSET_ISO_PARSERS: ThreadLocal<List<SimpleDateFormat>> = ThreadLocal.withInitial {
      listOf(
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ssZ",
        "yyyy-MM-dd'T'HH:mmXXX",
        "yyyy-MM-dd'T'HH:mmZ",
      ).map { pattern ->
        SimpleDateFormat(pattern, Locale.US)
      }
    }

    val UTC_DATE_ONLY_FORMAT: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
      SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = UTC_TZ }
    }

    val SCORES365_DATE_FORMAT: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
      SimpleDateFormat("dd/MM/yyyy", Locale.US).apply { timeZone = MatchDay.MAKKAH_TIMEZONE }
    }

    val RECENT_DATE_FORMAT: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
      SimpleDateFormat("dd/MM", Locale.US).apply { timeZone = MatchDay.MAKKAH_TIMEZONE }
    }

    val MAKKAH_CALENDAR: ThreadLocal<Calendar> = ThreadLocal.withInitial {
      Calendar.getInstance(MatchDay.MAKKAH_TIMEZONE)
    }
  }
}
