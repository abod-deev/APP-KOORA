package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.ArabicFootballTranslator
import com.example.data.remote.ConnectivityObserver
import com.example.data.remote.LeagueCatalog
import com.example.data.repository.FootballRepository
import com.example.domain.model.FavoriteTeamInfo
import com.example.domain.model.LeagueGroup
import com.example.domain.model.MatchDay
import com.example.domain.model.MatchFilter
import com.example.domain.model.MatchItem
import com.example.domain.model.MatchStatus
import com.example.domain.model.MatchStatusCounts
import com.example.domain.model.ThemePreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LeagueOptionItem(
  val slug: String,
  val arabicName: String,
  val logoUrl: String?,
  val priority: Int,
  val matchCountToday: Int,
  val isVisible: Boolean,
)

data class FavoriteTeamChip(
  val id: String,
  val arabicName: String,
  val logoUrl: String?,
)

sealed interface MatchesUiState {
  data object Loading : MatchesUiState
  data class Success(
    val leagueGroups: List<LeagueGroup>,
    val counts: MatchStatusCounts,
    val totalMatchesForDay: Int,
    val visibleMatchesForDay: Int,
    val favoritesMatchCount: Int,
  ) : MatchesUiState
  data class Error(val message: String) : MatchesUiState
}

data class MatchesScreenState(
  val selectedDate: MatchDay = MatchDay.today(),
  val selectedFilter: MatchFilter = MatchFilter.ALL,
  val onlyFavorites: Boolean = false,
  val searchQuery: String = "",
  val isRefreshing: Boolean = false,
  val isRefreshingLive: Boolean = false,
  val themePreference: ThemePreference = ThemePreference.SYSTEM,
  val selectedMatch: MatchItem? = null,
  val availableLeagues: List<LeagueOptionItem> = emptyList(),
  val hasCustomLeagueOrder: Boolean = false,
  val favoriteTeamIds: Set<String> = emptySet(),
  val favoriteTeams: List<FavoriteTeamChip> = emptyList(),
  val quickSearchSuggestions: List<String> = emptyList(),
  val hiddenLeaguesCount: Int = 0,
  val uiState: MatchesUiState = MatchesUiState.Loading,
  val liveTodayUiState: MatchesUiState = MatchesUiState.Loading,
  val liveTodayGroups: List<LeagueGroup> = emptyList(),
  val liveTodayCount: Int = 0,
  val requiresOnlineConnection: Boolean = false,
  val isCheckingConnection: Boolean = false,
)

private data class UserPrefsSnapshot(
  val hiddenLeagues: Set<String>,
  val favoriteTeams: Set<String>,
  val favoriteTeamMeta: Map<String, FavoriteTeamInfo>,
  val themePreference: ThemePreference,
  val leagueOrder: List<String>,
)

private data class FilterControlsSnapshot(
  val selectedDate: MatchDay,
  val selectedFilter: MatchFilter,
  val onlyFavorites: Boolean,
  val searchQuery: String,
  val selectedMatch: MatchItem?,
)

private data class DayMatchesPayload(
  val day: MatchDay,
  val result: Result<List<MatchItem>>,
)

private data class FeedDataSnapshot(
  val isRefreshing: Boolean,
  val isRefreshingLive: Boolean,
  val dayPayload: DayMatchesPayload?,
  val todayResult: Result<List<MatchItem>>?,
  val liveResult: Result<List<MatchItem>>?,
)

class MatchesViewModel(
  private val repository: FootballRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val connectivityObserver: ConnectivityObserver? = null,
  private val todayProvider: () -> MatchDay = { MatchDay.today() },
) : ViewModel() {

  private val selectedDate = MutableStateFlow(todayProvider())
  private val selectedFilter = MutableStateFlow(MatchFilter.ALL)
  private val onlyFavorites = MutableStateFlow(false)
  private val searchQuery = MutableStateFlow("")
  private val isRefreshing = MutableStateFlow(false)
  private val isRefreshingLive = MutableStateFlow(false)
  private val selectedMatch = MutableStateFlow<MatchItem?>(null)
  private val requiresOnlineConnection = MutableStateFlow(false)
  private val isCheckingConnection = MutableStateFlow(false)
  private val hasOpenedOnline = MutableStateFlow(connectivityObserver?.isOnline() ?: true)

  private val rawMatchesState = MutableStateFlow<DayMatchesPayload?>(null)
  private val todayMatchesResult = MutableStateFlow<Result<List<MatchItem>>?>(null)
  private val liveMatchesResult = MutableStateFlow<Result<List<MatchItem>>?>(null)

  private val isForegroundActive = MutableStateFlow(true)
  private var lastLiveSyncAtMs: Long = 0L
  private var lastCompletedRecoveryAtMs: Long = 0L
  private var disconnectGeneration: Long = 0L
  private var lastCompletedRecoveryDisconnectGen: Long = -1L
  private var inFlightRecoveryDisconnectGen: Long = -1L
  private var lastKnownToday: MatchDay = todayProvider()
  private var currentLoopIntervalMs: Long = 0L
  private var wasOfflineAfterLaunch: Boolean = false
  private val sessionStartLock = Any()
  private var onlineSessionStarted = false

  private var loadMatchesJob: Job? = null
  private var loadMatchesToken: Long = 0L
  private var loadTodayJob: Job? = null
  private var loadTodayToken: Long = 0L
  private var loadLiveJob: Job? = null
  private var loadLiveToken: Long = 0L
  private var refreshLiveTodayJob: Job? = null
  private var refreshLiveTodayToken: Long = 0L
  private var reconnectDispatchJob: Job? = null
  private var reconnectRecoveryJob: Job? = null
  private var liveAutoLoopJob: Job? = null
  private var lastSyncedFavoriteMeta: Map<String, Pair<String, String?>> = emptyMap()

  private val prefFlows = combine(
    preferencesRepository.hiddenLeaguesFlow,
    preferencesRepository.favoriteTeamsFlow,
    preferencesRepository.favoriteTeamMetaFlow,
    preferencesRepository.themePreferenceFlow,
    preferencesRepository.leagueOrderFlow,
  ) { hidden, favTeams, favMeta, theme, leagueOrder ->
    UserPrefsSnapshot(
      hiddenLeagues = hidden,
      favoriteTeams = favTeams,
      favoriteTeamMeta = favMeta,
      themePreference = theme,
      leagueOrder = leagueOrder,
    )
  }

  private val filterFlows = combine(
    selectedDate,
    selectedFilter,
    onlyFavorites,
    searchQuery,
    selectedMatch,
  ) { date, filter, favOnly, query, activeMatch ->
    FilterControlsSnapshot(
      selectedDate = date,
      selectedFilter = filter,
      onlyFavorites = favOnly,
      searchQuery = query,
      selectedMatch = activeMatch,
    )
  }

  private val feedFlows = combine(
    isRefreshing,
    isRefreshingLive,
    rawMatchesState,
    todayMatchesResult,
    liveMatchesResult,
  ) { refreshing, refreshingLive, dayPayload, todayResult, liveResult ->
    FeedDataSnapshot(
      isRefreshing = refreshing,
      isRefreshingLive = refreshingLive,
      dayPayload = dayPayload,
      todayResult = todayResult,
      liveResult = liveResult,
    )
  }

  private val onlineGateFlows = combine(
    requiresOnlineConnection,
    isCheckingConnection,
  ) { offlineGate, checking ->
    offlineGate to checking
  }

  val screenState: StateFlow<MatchesScreenState> = combine(
    filterFlows,
    feedFlows,
    prefFlows,
    onlineGateFlows,
    repository.leagueLogosVersion,
  ) { controls, feed, prefs, (offlineGate, checkingConnection), _ ->
    val date = controls.selectedDate
    val filter = controls.selectedFilter
    val favoritesOnly = controls.onlyFavorites
    val query = controls.searchQuery
    val activeSelectedMatch = controls.selectedMatch
    val rawResult = feed.dayPayload?.takeIf { it.day == date }?.result
    val todayResult = feed.todayResult
    val liveResult = feed.liveResult
    val today = todayProvider()

    val dayMatchesRaw = rawResult?.getOrNull().orEmpty()
    val livePool = liveResult?.getOrNull().orEmpty()
    // Carry over unfinished live matches (e.g. 11:00 PM kickoff still live after 12:00 AM) onto Today
    val allMatchesForDay = if (date == today && livePool.isNotEmpty()) {
      val byId = LinkedHashMap<String, MatchItem>(dayMatchesRaw.size + livePool.size)
      dayMatchesRaw.forEach { byId[it.id] = it }
      livePool.forEach { liveMatch ->
        if (liveMatch.status == MatchStatus.LIVE) {
          byId[liveMatch.id] = liveMatch
        }
      }
      byId.values.toList()
    } else {
      dayMatchesRaw
    }

    val allMatchesToday = if (date == today && rawResult?.isSuccess == true) {
      dayMatchesRaw
    } else {
      todayResult?.getOrNull().orEmpty()
    }
    val mergedTodayMatches = if (livePool.isEmpty()) {
      allMatchesToday
    } else {
      val byId = LinkedHashMap<String, MatchItem>(allMatchesToday.size + livePool.size)
      allMatchesToday.forEach { byId[it.id] = it }
      livePool.forEach { liveMatch ->
        if (liveMatch.status == MatchStatus.LIVE) {
          byId[liveMatch.id] = liveMatch
        }
      }
      byId.values.toList()
    }

    val availableLeagues = buildAvailableLeagues(
      todayMatches = mergedTodayMatches,
      activeDayMatches = allMatchesForDay,
      hidden = prefs.hiddenLeagues,
      leagueOrder = prefs.leagueOrder,
    )

    val favoriteTeamChips = buildFavoriteTeamChips(
      allMatches = allMatchesForDay,
      todayMatches = mergedTodayMatches,
      favoriteTeamIds = prefs.favoriteTeams,
      persistedMeta = prefs.favoriteTeamMeta,
    )

    val quickSuggestions = buildQuickSuggestions(
      availableLeagues = availableLeagues,
      favoriteTeamChips = favoriteTeamChips,
    )

    val uiState = when {
      rawResult == null -> MatchesUiState.Loading
      rawResult.isFailure -> MatchesUiState.Error(
        rawResult.exceptionOrNull()?.localizedMessage ?: "Network error",
      )
      else -> {
        val visibleMatches = allMatchesForDay.filter {
          LeagueCatalog.canonicalSlugOrSelf(it.leagueSlug) !in prefs.hiddenLeagues
        }
        val favoriteMatchesPool = visibleMatches.filter { match ->
          match.homeTeam.id in prefs.favoriteTeams ||
            match.awayTeam.id in prefs.favoriteTeams
        }

        val favoritesFiltered = if (favoritesOnly) {
          favoriteMatchesPool
        } else {
          visibleMatches
        }

        val counts = MatchStatusCounts(
          all = favoritesFiltered.size,
          live = favoritesFiltered.count { it.status == MatchStatus.LIVE },
          upcoming = favoritesFiltered.count {
            it.status == MatchStatus.UPCOMING || it.status == MatchStatus.POSTPONED
          },
          finished = favoritesFiltered.count { it.status == MatchStatus.FINISHED },
        )

        val statusFiltered = when (filter) {
          MatchFilter.ALL -> favoritesFiltered
          MatchFilter.LIVE -> favoritesFiltered.filter { it.status == MatchStatus.LIVE }
          MatchFilter.UPCOMING -> favoritesFiltered.filter {
            it.status == MatchStatus.UPCOMING || it.status == MatchStatus.POSTPONED
          }
          MatchFilter.FINISHED -> favoritesFiltered.filter { it.status == MatchStatus.FINISHED }
        }

        val trimmedQuery = query.trim()
        val searchFiltered = if (trimmedQuery.isEmpty()) {
          statusFiltered
        } else {
          statusFiltered.filter { match ->
            match.homeTeam.arabicName.contains(trimmedQuery, ignoreCase = true) ||
              match.homeTeam.name.contains(trimmedQuery, ignoreCase = true) ||
              match.awayTeam.arabicName.contains(trimmedQuery, ignoreCase = true) ||
              match.awayTeam.name.contains(trimmedQuery, ignoreCase = true) ||
              match.leagueArabicName.contains(trimmedQuery, ignoreCase = true) ||
              match.leagueName.contains(trimmedQuery, ignoreCase = true)
          }
        }

        val groups = groupAndSortMatches(
          matches = searchFiltered,
          favoriteTeams = prefs.favoriteTeams,
          leagueOrder = prefs.leagueOrder,
        )

        MatchesUiState.Success(
          leagueGroups = groups,
          counts = counts,
          totalMatchesForDay = allMatchesForDay.size,
          visibleMatchesForDay = visibleMatches.size,
          favoritesMatchCount = favoriteMatchesPool.size,
        )
      }
    }

    val liveTodayGroups: List<LeagueGroup>
    val liveTodayCount: Int
    val hasAnyLiveSourceSuccess = liveResult?.isSuccess == true || todayResult?.isSuccess == true
    val liveTodayUiState = when {
      liveResult == null && todayResult == null -> {
        liveTodayGroups = emptyList()
        liveTodayCount = 0
        MatchesUiState.Loading
      }
      !hasAnyLiveSourceSuccess -> {
        liveTodayGroups = emptyList()
        liveTodayCount = 0
        val errorMsg = liveResult?.exceptionOrNull()?.localizedMessage
          ?: todayResult?.exceptionOrNull()?.localizedMessage
          ?: "Network error"
        MatchesUiState.Error(errorMsg)
      }
      else -> {
        // Show ALL currently live matches across all competitions without exception (ignoring hiddenLeagues)
        val mergedLiveById = LinkedHashMap<String, MatchItem>()
        livePool.forEach { match ->
          if (match.status == MatchStatus.LIVE) mergedLiveById[match.id] = match
        }
        allMatchesToday.forEach { match ->
          if (match.status == MatchStatus.LIVE && match.id !in mergedLiveById) {
            mergedLiveById[match.id] = match
          }
        }
        if (date == today) {
          dayMatchesRaw.forEach { match ->
            if (match.status == MatchStatus.LIVE && match.id !in mergedLiveById) {
              mergedLiveById[match.id] = match
            }
          }
        }
        val allLiveNow = mergedLiveById.values.toList()
        val sortedLiveGroups = groupAndSortMatches(
          matches = allLiveNow,
          favoriteTeams = prefs.favoriteTeams,
          leagueOrder = prefs.leagueOrder,
        )
        liveTodayGroups = sortedLiveGroups
        liveTodayCount = allLiveNow.size
        MatchesUiState.Success(
          leagueGroups = sortedLiveGroups,
          counts = MatchStatusCounts(
            all = allMatchesToday.size.coerceAtLeast(allLiveNow.size),
            live = allLiveNow.size,
            upcoming = allMatchesToday.count {
              it.status == MatchStatus.UPCOMING || it.status == MatchStatus.POSTPONED
            },
            finished = allMatchesToday.count { it.status == MatchStatus.FINISHED },
          ),
          totalMatchesForDay = allMatchesToday.size.coerceAtLeast(allLiveNow.size),
          visibleMatchesForDay = allMatchesToday.size.coerceAtLeast(allLiveNow.size),
          favoritesMatchCount = 0,
        )
      }
    }

    MatchesScreenState(
      selectedDate = date,
      selectedFilter = filter,
      onlyFavorites = favoritesOnly,
      searchQuery = query,
      isRefreshing = feed.isRefreshing,
      isRefreshingLive = feed.isRefreshingLive,
      themePreference = prefs.themePreference,
      selectedMatch = activeSelectedMatch,
      availableLeagues = availableLeagues,
      hasCustomLeagueOrder = prefs.leagueOrder.isNotEmpty(),
      favoriteTeamIds = prefs.favoriteTeams,
      favoriteTeams = favoriteTeamChips,
      quickSearchSuggestions = quickSuggestions,
      hiddenLeaguesCount = availableLeagues.count { !it.isVisible },
      uiState = uiState,
      liveTodayUiState = liveTodayUiState,
      liveTodayGroups = liveTodayGroups,
      liveTodayCount = liveTodayCount,
      requiresOnlineConnection = offlineGate,
      isCheckingConnection = checkingConnection,
    )
  }.flowOn(Dispatchers.Default).stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = MatchesScreenState(
      requiresOnlineConnection = !(connectivityObserver?.isOnline() ?: true),
    ),
  )

  init {
    val onlineAtLaunch = connectivityObserver?.isOnline() ?: true
    if (!onlineAtLaunch) {
      hasOpenedOnline.value = false
      requiresOnlineConnection.value = true
      repository.clearSessionCache()
    } else {
      hasOpenedOnline.value = true
      requiresOnlineConnection.value = false
      ensureOnlineSessionStarted()
    }
    startLiveAutoRefreshLoop()
    observeConnectivityForGate()
  }

  private fun ensureOnlineSessionStarted() {
    val shouldStart = synchronized(sessionStartLock) {
      if (onlineSessionStarted) {
        false
      } else {
        onlineSessionStarted = true
        true
      }
    }
    if (shouldStart) {
      startOnlineSession()
    }
  }

  private fun startOnlineSession() {
    val today = todayProvider()
    if (selectedDate.value == today) {
      refreshTodayAndLiveSchedule(
        forceRefresh = false,
        showScheduleSpinner = false,
        showLiveSpinner = false,
      )
    } else {
      loadMatches(day = selectedDate.value, forceRefresh = false)
      loadTodayMatchesIfNeeded(forceRefresh = false)
      loadLiveMatches(forceRefresh = false)
    }
    if (repository.shouldWarmUpOnLaunch) {
      viewModelScope.launch {
        val preferred = try {
          val prefs = prefFlows.first()
          (prefs.leagueOrder + LeagueCatalog.topPresetSlugs).distinct()
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          LeagueCatalog.topPresetSlugs.toList()
        }
        repository.warmUpCacheOnLaunch(
          referenceToday = todayProvider(),
          preferredLeagueSlugs = preferred,
        )
      }
    }
  }

  fun setForegroundActive(active: Boolean) {
    val wasActive = isForegroundActive.value
    isForegroundActive.value = active
    if (!active) {
      reconnectDispatchJob?.cancel()
      reconnectDispatchJob = null
      reconnectRecoveryJob?.cancel()
      reconnectRecoveryJob = null
      return
    }
    if (!wasActive && hasOpenedOnline.value && connectivityObserver?.isOnline() != false) {
      val nowMs = repository.currentTimeMillis()
      val today = todayProvider()
      val dayRolledOver = handleDayRolloverIfNeeded(today)
      if (wasOfflineAfterLaunch) {
        scheduleReconnectRecovery(
          forceTodayRefresh = dayRolledOver,
          targetDisconnectGen = disconnectGeneration,
        )
        adjustLiveAutoRefreshLoopIfNeeded(nowMs)
        return
      }
      val elapsed = nowMs - lastLiveSyncAtMs
      val todayMissingOrFailed = todayMatchesResult.value == null || todayMatchesResult.value?.isFailure == true
      val liveMissingOrFailed = liveMatchesResult.value == null || liveMatchesResult.value?.isFailure == true
      val todayCacheStale = !repository.isDateCacheFresh(today, nowMs)
      val activeNeedsRefresh = hasActiveOrImminentTodayOrLive(nowMs) &&
        (lastLiveSyncAtMs <= 0L || elapsed !in 0L until 30_000L)
      if (dayRolledOver || todayMissingOrFailed || liveMissingOrFailed || todayCacheStale || activeNeedsRefresh) {
        refreshTodayAndLiveSchedule(
          forceRefresh = dayRolledOver || todayMissingOrFailed || liveMissingOrFailed || todayCacheStale || activeNeedsRefresh,
          showScheduleSpinner = false,
          showLiveSpinner = false,
        )
      }
      val currentDay = selectedDate.value
      if (currentDay != today) {
        val selectedPayload = rawMatchesState.value?.takeIf { it.day == currentDay }?.result
        if (selectedPayload == null || selectedPayload.isFailure || !repository.isDateCacheFresh(currentDay, nowMs)) {
          loadMatches(day = currentDay, forceRefresh = selectedPayload?.isFailure == true)
        }
      }
      adjustLiveAutoRefreshLoopIfNeeded(nowMs)
    }
  }

  private fun observeConnectivityForGate() {
    val observer = connectivityObserver ?: return
    viewModelScope.launch {
      var lastOnlineState: Boolean? = null
      observer.observeIsOnline()
        .distinctUntilChanged()
        .collect { online ->
          if (!online) {
            reconnectDispatchJob?.cancel()
            reconnectDispatchJob = null
            if (hasOpenedOnline.value) {
              disconnectGeneration += 1L
              wasOfflineAfterLaunch = true
            }
            lastOnlineState = false
            return@collect
          }
          if (!hasOpenedOnline.value) {
            hasOpenedOnline.value = true
            requiresOnlineConnection.value = false
            isCheckingConnection.value = false
            ensureOnlineSessionStarted()
          } else if (wasOfflineAfterLaunch || lastOnlineState == false) {
            if (!isForegroundActive.value) {
              wasOfflineAfterLaunch = true
            } else {
              val targetGen = disconnectGeneration
              reconnectDispatchJob?.cancel()
              reconnectDispatchJob = viewModelScope.launch {
                delay(RECONNECT_SETTLE_DELAY_MS)
                if (isActive &&
                  isForegroundActive.value &&
                  hasOpenedOnline.value &&
                  observer.isOnline() &&
                  (wasOfflineAfterLaunch || targetGen > lastCompletedRecoveryDisconnectGen)
                ) {
                  scheduleReconnectRecovery(targetDisconnectGen = disconnectGeneration)
                }
              }
            }
          }
          lastOnlineState = true
        }
    }
  }

  private fun handleDayRolloverIfNeeded(today: MatchDay = todayProvider()): Boolean {
    val previousToday = lastKnownToday
    if (today == previousToday) return false
    lastKnownToday = today
    if (selectedDate.value == previousToday) {
      selectedDate.value = today
    }
    return true
  }

  private fun scheduleReconnectRecovery(
    forceTodayRefresh: Boolean = false,
    targetDisconnectGen: Long = disconnectGeneration,
  ) {
    if (!hasOpenedOnline.value || !isForegroundActive.value) return
    if (connectivityObserver?.isOnline() == false) return
    val nowMs = repository.currentTimeMillis()
    val hasErroredFeed = rawMatchesState.value?.result?.isFailure == true ||
      todayMatchesResult.value?.isFailure == true ||
      liveMatchesResult.value?.isFailure == true
    val hasUnrecoveredDisconnect = wasOfflineAfterLaunch || targetDisconnectGen > lastCompletedRecoveryDisconnectGen
    val elapsedSinceSuccess = nowMs - lastCompletedRecoveryAtMs
    if (!forceTodayRefresh &&
      !hasErroredFeed &&
      !hasUnrecoveredDisconnect &&
      lastCompletedRecoveryAtMs > 0L &&
      elapsedSinceSuccess in 0L until 1_500L
    ) {
      return
    }
    if (inFlightRecoveryDisconnectGen == targetDisconnectGen && refreshLiveTodayJob?.isActive == true) {
      return
    }
    reconnectRecoveryJob?.cancel()
    reconnectRecoveryJob = viewModelScope.launch {
      val today = todayProvider()
      val dayRolledOver = handleDayRolloverIfNeeded(today)
      val currentDay = selectedDate.value
      val currentPayload = rawMatchesState.value?.takeIf { it.day == currentDay }?.result

      val todayErroredOrMissing = todayMatchesResult.value?.isFailure == true ||
        liveMatchesResult.value?.isFailure == true ||
        todayMatchesResult.value == null ||
        liveMatchesResult.value == null
      val todayStale = !repository.isDateCacheFresh(today) ||
        !repository.isLiveCacheFresh() ||
        hasActiveOrImminentTodayOrLive(nowMs)

      if (forceTodayRefresh || dayRolledOver || hasUnrecoveredDisconnect || todayErroredOrMissing || todayStale) {
        inFlightRecoveryDisconnectGen = targetDisconnectGen
        refreshTodayAndLiveSchedule(
          forceRefresh = true,
          showScheduleSpinner = currentDay == today && currentPayload?.isSuccess != true,
          showLiveSpinner = false,
          isReconnectRecovery = hasUnrecoveredDisconnect,
        )
      }

      if (currentDay != today) {
        val selectedNeedsRecover = hasUnrecoveredDisconnect ||
          currentPayload == null ||
          currentPayload.isFailure ||
          !repository.isDateCacheFresh(currentDay)
        if (selectedNeedsRecover) {
          loadMatches(
            day = currentDay,
            forceRefresh = hasUnrecoveredDisconnect || currentPayload?.isFailure == true,
          )
        }
      }
    }
  }

  fun retryOnlineConnection() {
    viewModelScope.launch {
      isCheckingConnection.value = true
      val onlineNow = connectivityObserver?.isOnline() ?: true
      if (onlineNow) {
        hasOpenedOnline.value = true
        requiresOnlineConnection.value = false
        ensureOnlineSessionStarted()
      } else {
        delay(250L)
        val rechecked = connectivityObserver.isOnline()
        if (rechecked) {
          hasOpenedOnline.value = true
          requiresOnlineConnection.value = false
          ensureOnlineSessionStarted()
        } else {
          requiresOnlineConnection.value = true
        }
      }
      isCheckingConnection.value = false
    }
  }

  fun selectDate(day: MatchDay) {
    if (selectedDate.value == day) return
    selectedDate.value = day
    loadMatches(day = day, forceRefresh = false)
    if (todayMatchesResult.value == null && day != todayProvider()) {
      loadTodayMatchesIfNeeded(forceRefresh = false)
    }
  }

  fun selectFilter(filter: MatchFilter) {
    selectedFilter.value = filter
  }

  fun setOnlyFavorites(enabled: Boolean) {
    onlyFavorites.value = enabled
  }

  fun toggleOnlyFavorites() {
    onlyFavorites.value = !onlyFavorites.value
  }

  fun updateSearchQuery(query: String) {
    searchQuery.value = query
  }

  fun refresh() {
    val today = todayProvider()
    val currentDay = selectedDate.value
    if (currentDay == today) {
      refreshTodayAndLiveSchedule(
        forceRefresh = true,
        showScheduleSpinner = true,
        showLiveSpinner = true,
      )
    } else {
      loadMatches(day = currentDay, forceRefresh = true)
      if (todayMatchesResult.value == null || !repository.isDateCacheFresh(today)) {
        loadTodayMatchesIfNeeded(forceRefresh = false)
      }
    }
  }

  fun refreshLiveToday() {
    refreshTodayAndLiveSchedule(
      forceRefresh = true,
      showScheduleSpinner = false,
      showLiveSpinner = true,
    )
  }

  fun refreshLiveTodayIfStale() {
    if (isRefreshingLive.value && refreshLiveTodayJob?.isActive == true) return
    if (repository.isLiveCacheFresh() &&
      todayMatchesResult.value?.isSuccess == true &&
      liveMatchesResult.value?.isSuccess == true
    ) {
      return
    }
    refreshTodayAndLiveSchedule(
      forceRefresh = !repository.isLiveCacheFresh(),
      showScheduleSpinner = false,
      showLiveSpinner = true,
    )
  }

  private fun refreshTodayAndLiveSchedule(
    forceRefresh: Boolean,
    showScheduleSpinner: Boolean,
    showLiveSpinner: Boolean,
    isReconnectRecovery: Boolean = false,
  ) {
    val today = todayProvider()
    val token = ++refreshLiveTodayToken
    val capturedDisconnectGen = disconnectGeneration
    refreshLiveTodayJob?.cancel()
    val capturedScheduleToken = if (showScheduleSpinner || selectedDate.value == today) {
      if (showScheduleSpinner) {
        loadMatchesJob?.cancel()
        ++loadMatchesToken
      } else {
        loadMatchesToken
      }
    } else {
      loadMatchesToken
    }

    if (!forceRefresh) {
      val cachedToday = repository.getCachedMatchesForDate(today)
      val cachedLive = repository.getCachedLiveMatches()
      if (cachedToday != null) {
        todayMatchesResult.value = Result.success(cachedToday)
        if (selectedDate.value == today && loadMatchesToken == capturedScheduleToken) {
          rawMatchesState.value = DayMatchesPayload(today, Result.success(cachedToday))
        }
      }
      if (cachedLive != null) {
        liveMatchesResult.value = Result.success(cachedLive)
      }
      if (cachedToday != null && cachedLive != null) {
        syncFavoriteTeamsMetadata(cachedToday + cachedLive)
        if (repository.isDateCacheFresh(today) && repository.isLiveCacheFresh()) {
          isRefreshing.value = false
          isRefreshingLive.value = false
          return
        }
      }
    }

    if (showScheduleSpinner) {
      isRefreshing.value = true
    } else if (!forceRefresh &&
      selectedDate.value == today &&
      rawMatchesState.value?.takeIf { it.day == today }?.result?.isSuccess != true
    ) {
      rawMatchesState.value = null
    }
    if (showLiveSpinner) {
      isRefreshingLive.value = true
    }

    refreshLiveTodayJob = viewModelScope.launch {
      try {
        val result = repository.refreshTodayAndLive(
          referenceToday = today,
          forceRefresh = forceRefresh,
        )
        if (refreshLiveTodayToken != token) return@launch

        result.fold(
          onSuccess = { sync ->
            val syncNowMs = repository.currentTimeMillis()
            lastLiveSyncAtMs = syncNowMs
            lastKnownToday = today
            if (capturedDisconnectGen == disconnectGeneration &&
              connectivityObserver?.isOnline() != false
            ) {
              if (wasOfflineAfterLaunch || isReconnectRecovery || capturedDisconnectGen > lastCompletedRecoveryDisconnectGen) {
                wasOfflineAfterLaunch = false
                lastCompletedRecoveryDisconnectGen = capturedDisconnectGen
                lastCompletedRecoveryAtMs = syncNowMs
              }
            }
            val liveSuccess = Result.success(sync.liveMatches)
            val todaySuccess = Result.success(sync.todayMatches)
            liveMatchesResult.value = liveSuccess
            todayMatchesResult.value = todaySuccess
            if (selectedDate.value == today && loadMatchesToken == capturedScheduleToken) {
              rawMatchesState.value = DayMatchesPayload(today, todaySuccess)
            }
            syncFavoriteTeamsMetadata(sync.liveMatches + sync.todayMatches)
            adjustLiveAutoRefreshLoopIfNeeded(syncNowMs)
          },
          onFailure = { error ->
            val failure = Result.failure<List<MatchItem>>(error)
            if (liveMatchesResult.value?.isSuccess != true) {
              liveMatchesResult.value = failure
            }
            if (todayMatchesResult.value?.isSuccess != true) {
              todayMatchesResult.value = failure
            }
            if (selectedDate.value == today && loadMatchesToken == capturedScheduleToken) {
              val existingForDay = rawMatchesState.value?.takeIf { it.day == today }?.result
              if (existingForDay?.isSuccess != true) {
                rawMatchesState.value = DayMatchesPayload(today, failure)
              }
            }
          },
        )
      } finally {
        if (refreshLiveTodayToken == token) {
          if (isReconnectRecovery || inFlightRecoveryDisconnectGen == capturedDisconnectGen) {
            inFlightRecoveryDisconnectGen = -1L
          }
          if (showLiveSpinner) isRefreshingLive.value = false
          if (showScheduleSpinner) isRefreshing.value = false
        }
      }
    }
  }

  fun saveLeagueOrder(orderedSlugs: List<String>) {
    viewModelScope.launch {
      preferencesRepository.saveLeagueOrder(orderedSlugs)
    }
  }

  fun resetLeagueOrder() {
    viewModelScope.launch {
      preferencesRepository.resetLeagueOrder()
    }
  }

  fun toggleFavoriteTeam(
    teamId: String,
    arabicName: String? = null,
    logoUrl: String? = null,
  ) {
    viewModelScope.launch {
      val resolved = resolveTeamMetaForToggle(teamId, arabicName, logoUrl)
      preferencesRepository.toggleFavoriteTeam(
        teamId = teamId,
        arabicName = resolved.first,
        logoUrl = resolved.second,
      )
    }
  }

  fun setLeagueVisible(leagueSlug: String, visible: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setLeagueVisible(leagueSlug, visible)
    }
  }

  fun showAllLeagues() {
    viewModelScope.launch {
      preferencesRepository.showAllLeagues()
    }
  }

  fun showOnlyTopLeagues() {
    viewModelScope.launch {
      val allSlugs = screenState.value.availableLeagues.map { it.slug }.toSet()
      val toHide = allSlugs - LeagueCatalog.topPresetSlugs
      preferencesRepository.setHiddenLeagues(toHide)
    }
  }

  fun hideAllLeagues() {
    viewModelScope.launch {
      val allSlugs = screenState.value.availableLeagues.map { it.slug }.toSet()
      preferencesRepository.setHiddenLeagues(allSlugs)
    }
  }

  fun cycleThemePreference() {
    val next = when (screenState.value.themePreference) {
      ThemePreference.SYSTEM -> ThemePreference.DARK
      ThemePreference.DARK -> ThemePreference.LIGHT
      ThemePreference.LIGHT -> ThemePreference.SYSTEM
    }
    setThemePreference(next)
  }

  fun setThemePreference(preference: ThemePreference) {
    viewModelScope.launch {
      preferencesRepository.setThemePreference(preference)
    }
  }

  fun selectMatchForDetail(match: MatchItem?) {
    selectedMatch.value = match
  }

  private fun resolveTeamMetaForToggle(
    teamId: String,
    arabicName: String?,
    logoUrl: String?,
  ): Pair<String?, String?> {
    val cleanInputName = arabicName?.trim()?.takeIf { it.isNotBlank() && it != "فريق مفضل" }
    val cleanInputLogo = logoUrl?.trim()?.takeIf { it.isNotBlank() }
    if (cleanInputName != null && cleanInputLogo != null) {
      return cleanInputName to cleanInputLogo
    }
    val pools = rawMatchesState.value?.result?.getOrNull().orEmpty() +
      todayMatchesResult.value?.getOrNull().orEmpty()
    for (match in pools) {
      if (match.homeTeam.id == teamId) {
        return (cleanInputName ?: match.homeTeam.arabicName) to (cleanInputLogo ?: match.homeTeam.logoUrl)
      }
      if (match.awayTeam.id == teamId) {
        return (cleanInputName ?: match.awayTeam.arabicName) to (cleanInputLogo ?: match.awayTeam.logoUrl)
      }
    }
    val cachedTeam = repository.getCachedTeamInfo(teamId)
    return (cleanInputName ?: cachedTeam?.arabicName) to (cleanInputLogo ?: cachedTeam?.logoUrl)
  }

  private fun syncFavoriteTeamsMetadata(matches: List<MatchItem>) {
    if (matches.isEmpty()) return
    val currentFavIds = screenState.value.favoriteTeamIds
    if (currentFavIds.isEmpty()) return
    val changed = mutableListOf<FavoriteTeamInfo>()
    val seen = HashSet<String>()
    val nextSynced = HashMap<String, Pair<String, String?>>(lastSyncedFavoriteMeta)
    matches.forEach { match ->
      if (match.homeTeam.id in currentFavIds && seen.add(match.homeTeam.id)) {
        val signature = match.homeTeam.arabicName to match.homeTeam.logoUrl
        if (lastSyncedFavoriteMeta[match.homeTeam.id] != signature) {
          nextSynced[match.homeTeam.id] = signature
          changed += FavoriteTeamInfo(
            id = match.homeTeam.id,
            arabicName = match.homeTeam.arabicName,
            logoUrl = match.homeTeam.logoUrl,
          )
        }
      }
      if (match.awayTeam.id in currentFavIds && seen.add(match.awayTeam.id)) {
        val signature = match.awayTeam.arabicName to match.awayTeam.logoUrl
        if (lastSyncedFavoriteMeta[match.awayTeam.id] != signature) {
          nextSynced[match.awayTeam.id] = signature
          changed += FavoriteTeamInfo(
            id = match.awayTeam.id,
            arabicName = match.awayTeam.arabicName,
            logoUrl = match.awayTeam.logoUrl,
          )
        }
      }
    }
    if (changed.isNotEmpty()) {
      lastSyncedFavoriteMeta = nextSynced
      viewModelScope.launch {
        preferencesRepository.cacheFavoriteTeamsMeta(changed)
      }
    }
  }

  private fun groupAndSortMatches(
    matches: List<MatchItem>,
    favoriteTeams: Set<String>,
    leagueOrder: List<String>,
  ): List<LeagueGroup> {
    val orderIndexMap = leagueOrder.withIndex().associate {
      LeagueCatalog.canonicalSlugOrSelf(it.value) to it.index
    }
    val hasCustomOrder = orderIndexMap.isNotEmpty()

    return matches
      .groupBy { LeagueCatalog.canonicalSlugOrSelf(it.leagueSlug).ifBlank { it.leagueSlug } }
      .map { (slug, leagueMatches) ->
        val first = leagueMatches.first()
        LeagueGroup(
          leagueSlug = slug,
          leagueName = first.leagueName,
          leagueArabicName = LeagueCatalog.arabicLeagueName(slug, first.leagueName),
          leagueLogoUrl = first.leagueLogoUrl ?: LeagueCatalog.fallbackLeagueLogoUrl(slug),
          priority = LeagueCatalog.leaguePriority(slug),
          matches = leagueMatches.sortedByDescending { match ->
            match.homeTeam.id in favoriteTeams || match.awayTeam.id in favoriteTeams
          },
        )
      }
      .sortedWith(
        if (hasCustomOrder) {
          compareBy<LeagueGroup> { orderIndexMap[it.leagueSlug] ?: Int.MAX_VALUE }
            .thenBy { it.priority }
            .thenBy { it.leagueArabicName }
        } else {
          compareBy<LeagueGroup> { it.priority }
            .thenBy { it.leagueArabicName }
        },
      )
  }

  private fun buildFavoriteTeamChips(
    allMatches: List<MatchItem>,
    todayMatches: List<MatchItem>,
    favoriteTeamIds: Set<String>,
    persistedMeta: Map<String, FavoriteTeamInfo>,
  ): List<FavoriteTeamChip> {
    if (favoriteTeamIds.isEmpty()) return emptyList()
    val byId = LinkedHashMap<String, FavoriteTeamChip>()
    (allMatches + todayMatches).forEach { match ->
      if (match.homeTeam.id in favoriteTeamIds && match.homeTeam.id !in byId) {
        byId[match.homeTeam.id] = FavoriteTeamChip(
          id = match.homeTeam.id,
          arabicName = ArabicFootballTranslator.sanitizeTeamDisplayName(match.homeTeam.arabicName),
          logoUrl = match.homeTeam.logoUrl,
        )
      }
      if (match.awayTeam.id in favoriteTeamIds && match.awayTeam.id !in byId) {
        byId[match.awayTeam.id] = FavoriteTeamChip(
          id = match.awayTeam.id,
          arabicName = ArabicFootballTranslator.sanitizeTeamDisplayName(match.awayTeam.arabicName),
          logoUrl = match.awayTeam.logoUrl,
        )
      }
    }
    favoriteTeamIds.forEach { id ->
      if (id !in byId) {
        val persisted = persistedMeta[id]
        val cached = if (persisted == null) repository.getCachedTeamInfo(id) else null
        val rawName = persisted?.arabicName ?: cached?.arabicName ?: "فريق مفضل"
        val cleanName = if (rawName == "فريق مفضل") {
          rawName
        } else {
          ArabicFootballTranslator.sanitizeTeamDisplayName(rawName)
        }
        byId[id] = FavoriteTeamChip(
          id = id,
          arabicName = cleanName,
          logoUrl = persisted?.logoUrl ?: cached?.logoUrl,
        )
      }
    }
    return byId.values.toList()
  }

  private fun buildQuickSuggestions(
    availableLeagues: List<LeagueOptionItem>,
    favoriteTeamChips: List<FavoriteTeamChip>,
  ): List<String> {
    val teamNames = favoriteTeamChips.map { it.arabicName }.filter { it != "فريق مفضل" }.take(3)
    val activeLeagues = availableLeagues
      .filter { it.isVisible && it.matchCountToday > 0 }
      .sortedBy { it.priority }
      .map { it.arabicName }
      .take(4)
    return (teamNames + activeLeagues).distinct().take(5)
  }

  private fun buildAvailableLeagues(
    todayMatches: List<MatchItem>,
    activeDayMatches: List<MatchItem>,
    hidden: Set<String>,
    leagueOrder: List<String>,
  ): List<LeagueOptionItem> {
    val todayBySlug = todayMatches.groupBy {
      LeagueCatalog.canonicalSlugOrSelf(it.leagueSlug).ifBlank { it.leagueSlug }
    }
    val activeDayBySlug = activeDayMatches.groupBy {
      LeagueCatalog.canonicalSlugOrSelf(it.leagueSlug).ifBlank { it.leagueSlug }
    }
    val combined = LinkedHashMap<String, LeagueOptionItem>()

    LeagueCatalog.trackedLeagues.forEach { config ->
      val canonical = LeagueCatalog.canonicalSlugOrSelf(config.slug)
      val todayList = todayBySlug[canonical].orEmpty()
      val dayList = activeDayBySlug[canonical].orEmpty()
      val logoUrl = todayList.firstNotNullOfOrNull { it.leagueLogoUrl }
        ?: dayList.firstNotNullOfOrNull { it.leagueLogoUrl }
        ?: LeagueCatalog.fallbackLeagueLogoUrl(canonical)
      combined[canonical] = LeagueOptionItem(
        slug = canonical,
        arabicName = config.arabicName,
        logoUrl = logoUrl,
        priority = config.priority,
        matchCountToday = todayList.size,
        isVisible = canonical !in hidden,
      )
    }

    (todayBySlug.keys + activeDayBySlug.keys).forEach { slug ->
      if (slug !in combined) {
        val todayList = todayBySlug[slug].orEmpty()
        val dayList = activeDayBySlug[slug].orEmpty()
        val sample = todayList.firstOrNull() ?: dayList.firstOrNull() ?: return@forEach
        val logoUrl = todayList.firstNotNullOfOrNull { it.leagueLogoUrl }
          ?: dayList.firstNotNullOfOrNull { it.leagueLogoUrl }
          ?: LeagueCatalog.fallbackLeagueLogoUrl(slug)
        combined[slug] = LeagueOptionItem(
          slug = slug,
          arabicName = LeagueCatalog.arabicLeagueName(slug, sample.leagueName),
          logoUrl = logoUrl,
          priority = LeagueCatalog.leaguePriority(slug),
          matchCountToday = todayList.size,
          isVisible = slug !in hidden,
        )
      }
    }

    val orderIndexMap = leagueOrder.withIndex().associate {
      LeagueCatalog.canonicalSlugOrSelf(it.value) to it.index
    }
    val comparator = if (orderIndexMap.isNotEmpty()) {
      compareBy<LeagueOptionItem> { orderIndexMap[it.slug] ?: Int.MAX_VALUE }
        .thenBy { it.priority }
        .thenBy { it.arabicName }
    } else {
      compareBy<LeagueOptionItem> { it.priority }
        .thenBy { it.arabicName }
    }
    return combined.values.sortedWith(comparator)
  }

  private fun loadMatches(day: MatchDay, forceRefresh: Boolean) {
    val today = todayProvider()
    val token = ++loadMatchesToken
    loadMatchesJob?.cancel()
    if (!forceRefresh) {
      isRefreshing.value = false
    }
    loadMatchesJob = viewModelScope.launch {
      try {
        if (!forceRefresh) {
          val cached = repository.getCachedMatchesForDate(day)
          if (cached != null) {
            if (selectedDate.value == day && loadMatchesToken == token) {
              rawMatchesState.value = DayMatchesPayload(day, Result.success(cached))
            }
            if (day == today && loadMatchesToken == token) {
              todayMatchesResult.value = Result.success(cached)
            }
            syncFavoriteTeamsMetadata(cached)
            if (repository.isDateCacheFresh(day)) return@launch
          }
        }

        val currentForDay = rawMatchesState.value?.takeIf { it.day == day }?.result
        val hasExistingSuccess = !forceRefresh &&
          selectedDate.value == day &&
          currentForDay?.isSuccess == true
        if (forceRefresh) {
          isRefreshing.value = true
        } else if (!hasExistingSuccess && selectedDate.value == day) {
          rawMatchesState.value = null
        }

        val result = repository.getMatchesForDate(
          day = day,
          forceRefresh = forceRefresh,
          onPreliminaryMatches = { prelim ->
            if (loadMatchesToken != token) return@getMatchesForDate
            val prelimResult = Result.success(prelim)
            val existingForDay = rawMatchesState.value?.takeIf { it.day == day }?.result
            if (selectedDate.value == day && (!forceRefresh || existingForDay?.isSuccess != true)) {
              rawMatchesState.value = DayMatchesPayload(day, prelimResult)
            }
            if (day == today && todayMatchesResult.value?.isSuccess != true) {
              todayMatchesResult.value = prelimResult
            }
          },
        )
        if (loadMatchesToken != token) return@launch
        if (selectedDate.value == day) {
          val existingForDay = rawMatchesState.value?.takeIf { it.day == day }?.result
          val keepExistingOnFail = result.isFailure && existingForDay?.isSuccess == true
          if (!keepExistingOnFail) {
            rawMatchesState.value = DayMatchesPayload(day, result)
          }
        }
        if (day == today && (result.isSuccess || todayMatchesResult.value?.isSuccess != true)) {
          todayMatchesResult.value = result
        }
        result.getOrNull()?.let { syncFavoriteTeamsMetadata(it) }
      } finally {
        if (loadMatchesToken == token) {
          isRefreshing.value = false
        }
      }
    }
  }

  private fun loadTodayMatchesIfNeeded(forceRefresh: Boolean) {
    val today = todayProvider()
    val token = ++loadTodayToken
    loadTodayJob?.cancel()
    loadTodayJob = viewModelScope.launch {
      if (!forceRefresh) {
        val cached = repository.getCachedMatchesForDate(today)
        if (cached != null) {
          todayMatchesResult.value = Result.success(cached)
          if (repository.isDateCacheFresh(today)) return@launch
        }
      }
      val result = repository.getMatchesForDate(day = today, forceRefresh = forceRefresh)
      if (loadTodayToken != token) return@launch
      if (result.isSuccess || todayMatchesResult.value?.isSuccess != true) {
        todayMatchesResult.value = result
      }
      result.getOrNull()?.let { syncFavoriteTeamsMetadata(it) }
    }
  }

  private fun loadLiveMatches(forceRefresh: Boolean) {
    val today = todayProvider()
    val token = ++loadLiveToken
    loadLiveJob?.cancel()
    loadLiveJob = viewModelScope.launch {
      if (!forceRefresh) {
        val cached = repository.getCachedLiveMatches()
        if (cached != null) {
          liveMatchesResult.value = Result.success(cached)
          if (repository.isLiveCacheFresh()) return@launch
        }
      }
      val result = repository.getLiveMatches(forceRefresh = forceRefresh, referenceToday = today)
      if (loadLiveToken != token) return@launch
      if (result.isSuccess) {
        lastLiveSyncAtMs = repository.currentTimeMillis()
      }
      if (result.isSuccess || liveMatchesResult.value?.isSuccess != true) {
        liveMatchesResult.value = result
      }
      result.getOrNull()?.let { syncFavoriteTeamsMetadata(it) }
    }
  }

  private fun recommendedAutoRefreshIntervalMs(nowMs: Long): Long? {
    val today = todayProvider()
    val todayMatches = todayMatchesResult.value?.getOrNull()
      ?: rawMatchesState.value?.takeIf { it.day == today }?.result?.getOrNull()
      ?: emptyList()
    val todayById = todayMatches.associateBy { it.id }
    val liveNow = liveMatchesResult.value?.getOrNull().orEmpty()

    val hasActiveLiveCarryover = liveNow.any { match ->
      match.status == MatchStatus.LIVE &&
        (todayById[match.id]?.status ?: MatchStatus.LIVE) == MatchStatus.LIVE
    }
    if (hasActiveLiveCarryover) return 45_000L

    if (todayMatches.any { match ->
        match.status == MatchStatus.LIVE ||
          (match.status == MatchStatus.UPCOMING &&
            match.epochMillis in (nowMs - 20 * 60_000L)..(nowMs + 1_200_000L))
      }
    ) {
      return 45_000L
    }

    val hasSuspendedCarryover = liveNow.any { match ->
      match.status == MatchStatus.SUSPENDED &&
        (todayById[match.id]?.status ?: MatchStatus.SUSPENDED) == MatchStatus.SUSPENDED
    }
    if (hasSuspendedCarryover || todayMatches.any { match ->
        match.status == MatchStatus.SUSPENDED ||
          (match.status == MatchStatus.UPCOMING &&
            match.epochMillis in (nowMs - 3 * 3_600_000L) until (nowMs - 20 * 60_000L))
      }
    ) {
      return 60_000L
    }

    if (todayMatches.any { match ->
        match.status == MatchStatus.POSTPONED ||
          match.status == MatchStatus.ABANDONED ||
          match.status == MatchStatus.UNKNOWN ||
          (match.status == MatchStatus.UPCOMING &&
            match.epochMillis in (nowMs - 8 * 3_600_000L) until (nowMs - 3 * 3_600_000L))
      }
    ) {
      return 4 * 60_000L
    }

    return null
  }

  private fun hasActiveOrImminentTodayOrLive(nowMs: Long): Boolean {
    val interval = recommendedAutoRefreshIntervalMs(nowMs)
    return interval == 45_000L || interval == 60_000L
  }

  private fun adjustLiveAutoRefreshLoopIfNeeded(nowMs: Long = repository.currentTimeMillis()) {
    val target = recommendedAutoRefreshIntervalMs(nowMs)
    if (target != null && (liveAutoLoopJob?.isActive != true || (currentLoopIntervalMs > 0L && target < currentLoopIntervalMs))) {
      startLiveAutoRefreshLoop()
    }
  }

  private fun startLiveAutoRefreshLoop() {
    liveAutoLoopJob?.cancel()
    liveAutoLoopJob = viewModelScope.launch {
      while (isActive) {
        val nextInterval = recommendedAutoRefreshIntervalMs(repository.currentTimeMillis()) ?: 45_000L
        currentLoopIntervalMs = nextInterval
        delay(nextInterval)
        if (!isForegroundActive.value) continue
        if (!hasOpenedOnline.value || connectivityObserver?.isOnline() == false) continue
        if (refreshLiveTodayJob?.isActive == true) continue
        val today = todayProvider()
        if (handleDayRolloverIfNeeded(today)) {
          refreshTodayAndLiveSchedule(
            forceRefresh = true,
            showScheduleSpinner = false,
            showLiveSpinner = false,
          )
          continue
        }
        val nowMs = repository.currentTimeMillis()
        val requiredInterval = recommendedAutoRefreshIntervalMs(nowMs) ?: continue
        val minElapsed = (requiredInterval - 10_000L).coerceAtLeast(35_000L)
        val elapsedSinceSync = nowMs - lastLiveSyncAtMs
        if (lastLiveSyncAtMs > 0L && elapsedSinceSync in 0L until minElapsed) continue
        refreshTodayAndLiveSchedule(
          forceRefresh = true,
          showScheduleSpinner = false,
          showLiveSpinner = false,
        )
      }
    }
  }

  internal fun isReconnectRecoveryPending(): Boolean = wasOfflineAfterLaunch

  internal fun isReconnectRecoveryInFlight(): Boolean =
    inFlightRecoveryDisconnectGen >= 0L && refreshLiveTodayJob?.isActive == true

  companion object {
    private const val RECONNECT_SETTLE_DELAY_MS = 350L
  }

  class Factory(
    private val repository: FootballRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val connectivityObserver: ConnectivityObserver? = null,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return MatchesViewModel(repository, preferencesRepository, connectivityObserver) as T
    }
  }
}
