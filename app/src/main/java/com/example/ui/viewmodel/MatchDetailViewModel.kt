package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.ConnectivityObserver
import com.example.data.remote.LeagueCatalog
import com.example.data.repository.FootballRepository
import com.example.domain.model.LineupStatus
import com.example.domain.model.MatchDetailData
import com.example.domain.model.MatchItem
import com.example.domain.model.MatchStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface MatchDetailUiState {
  data class Loading(val previewMatch: MatchItem?) : MatchDetailUiState
  data class Success(
    val data: MatchDetailData,
    val isRefreshing: Boolean = false,
    val refreshErrorCount: Int = 0,
  ) : MatchDetailUiState
  data class Error(val message: String, val previewMatch: MatchItem?) : MatchDetailUiState
}

class MatchDetailViewModel(
  private val repository: FootballRepository,
  private val leagueSlug: String,
  private val eventId: String,
  private val connectivityObserver: ConnectivityObserver? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow<MatchDetailUiState>(
    repository.getCachedMatchDetail(eventId)?.let { MatchDetailUiState.Success(it) }
      ?: MatchDetailUiState.Loading(repository.getCachedMatch(eventId)),
  )
  val uiState: StateFlow<MatchDetailUiState> = _uiState.asStateFlow()

  private val _standingsState = MutableStateFlow<LeagueStandingsUiState>(LeagueStandingsUiState.Loading)
  val standingsState: StateFlow<LeagueStandingsUiState> = _standingsState.asStateFlow()

  private val isActiveForAutoRefresh = MutableStateFlow(true)
  private var pendingReconnectRecovery: Boolean = connectivityObserver?.isOnline() == false
  private var disconnectGeneration: Long = if (pendingReconnectRecovery) 1L else 0L
  private var inFlightRecoveryDisconnectGen: Long = -1L
  private var reconnectDispatchJob: Job? = null
  private var currentAutoRefreshIntervalMs: Long = 0L
  private var lastDetailAttemptAtMs: Long = 0L
  private var loadJob: Job? = null
  private var loadRequestToken: Long = 0L
  private var autoRefreshJob: Job? = null
  private var standingsJob: Job? = null
  private var standingsRequestToken: Long = 0L
  private var loadedStandingsSlug: String? = null

  init {
    val cachedDetail = repository.getCachedMatchDetail(eventId)
    val detailTtl = repository.recommendedDetailTtlMs(cachedDetail)
    val isFresh = cachedDetail != null && repository.isMatchDetailFresh(eventId, ttlMs = detailTtl)
    if (!isFresh) {
      loadDetail(silent = cachedDetail != null)
    }
    val initialStatus = cachedDetail?.match?.status
    if (!isTerminalStatus(initialStatus)) {
      startLiveAutoRefresh()
    }
    observeConnectivityForRecovery()
  }

  private fun isTerminalStatus(status: MatchStatus?): Boolean =
    status == MatchStatus.FINISHED ||
      status == MatchStatus.CANCELED

  private fun currentMatchAndLineup(): Pair<MatchItem?, LineupStatus> =
    when (val state = _uiState.value) {
      is MatchDetailUiState.Success -> state.data.match to state.data.lineupStatus
      is MatchDetailUiState.Loading -> state.previewMatch to LineupStatus.NONE
      is MatchDetailUiState.Error -> state.previewMatch to LineupStatus.NONE
    }

  private fun autoRefreshIntervalMs(nowMs: Long = repository.currentTimeMillis()): Long? {
    val (match, lineupStatus) = currentMatchAndLineup()
    val status = match?.status ?: return null
    if (isTerminalStatus(status)) return null
    return when (status) {
      MatchStatus.LIVE -> 30_000L
      MatchStatus.SUSPENDED -> 50_000L
      MatchStatus.POSTPONED -> 4 * 60_000L
      MatchStatus.ABANDONED -> 5 * 60_000L
      MatchStatus.UNKNOWN -> 3 * 60_000L
      MatchStatus.UPCOMING -> {
        val epoch = match.epochMillis
        when {
          epoch > 0L && epoch <= nowMs + 60_000L -> {
            val overdueMs = nowMs - epoch
            when {
              overdueMs <= 15 * 60_000L -> 30_000L
              overdueMs <= 3 * 3_600_000L -> 60_000L
              else -> 4 * 60_000L
            }
          }
          epoch > 0L && epoch <= nowMs + 75 * 60_000L && lineupStatus != LineupStatus.OFFICIAL -> 30_000L
          else -> null
        }
      }
      MatchStatus.FINISHED, MatchStatus.CANCELED -> null
    }
  }

  private fun isAutoRefreshEligible(nowMs: Long = repository.currentTimeMillis()): Boolean =
    autoRefreshIntervalMs(nowMs) != null

  fun setActiveForAutoRefresh(active: Boolean) {
    val wasActive = isActiveForAutoRefresh.value
    isActiveForAutoRefresh.value = active
    if (!active) {
      reconnectDispatchJob?.cancel()
      reconnectDispatchJob = null
      autoRefreshJob?.cancel()
      autoRefreshJob = null
      currentAutoRefreshIntervalMs = 0L
      return
    }
    if (!wasActive) {
      val online = connectivityObserver?.isOnline() != false
      val recoveringFromOffline = pendingReconnectRecovery && online
      val (match, _) = currentMatchAndLineup()
      if (!isTerminalStatus(match?.status)) {
        startLiveAutoRefresh()
      }
      if (online) {
        if (recoveringFromOffline) {
          attemptReconnectRecovery()
        } else if (!isTerminalStatus(match?.status)) {
          val successData = (_uiState.value as? MatchDetailUiState.Success)?.data
          val ttl = repository.recommendedDetailTtlMs(successData).coerceAtLeast(25_000L)
          val stale = successData == null || !repository.isMatchDetailFresh(eventId, ttlMs = ttl)
          val shouldRefresh = stale && (_uiState.value is MatchDetailUiState.Error || isAutoRefreshEligible())
          if (shouldRefresh) {
            loadDetail(
              silent = _uiState.value is MatchDetailUiState.Success,
              forceRefresh = false,
            )
          }
        }
      }
    }
  }

  private fun attemptReconnectRecovery() {
    if (!pendingReconnectRecovery) return
    if (!isActiveForAutoRefresh.value) return
    if (connectivityObserver?.isOnline() == false) return

    val targetGen = disconnectGeneration
    if (inFlightRecoveryDisconnectGen == targetGen && loadJob?.isActive == true) {
      return
    }

    val (match, _) = currentMatchAndLineup()
    val state = _uiState.value
    val terminalLoaded = state is MatchDetailUiState.Success && isTerminalStatus(match?.status)
    if (!terminalLoaded) {
      inFlightRecoveryDisconnectGen = targetGen
      loadDetail(
        silent = state is MatchDetailUiState.Success,
        forceRefresh = true,
        isReconnectRecovery = true,
      )
    } else {
      pendingReconnectRecovery = false
    }

    if (loadedStandingsSlug != null && _standingsState.value is LeagueStandingsUiState.Error) {
      loadStandingsIfNeeded(forceRefresh = true)
    }
  }

  private fun observeConnectivityForRecovery() {
    val observer = connectivityObserver ?: return
    viewModelScope.launch {
      observer.observeIsOnline()
        .distinctUntilChanged()
        .collect { online ->
          if (!online) {
            reconnectDispatchJob?.cancel()
            reconnectDispatchJob = null
            disconnectGeneration += 1L
            pendingReconnectRecovery = true
            return@collect
          }
          if (!pendingReconnectRecovery) return@collect
          if (!isActiveForAutoRefresh.value) return@collect
          reconnectDispatchJob?.cancel()
          reconnectDispatchJob = viewModelScope.launch {
            delay(RECONNECT_SETTLE_DELAY_MS)
            if (isActive && pendingReconnectRecovery && isActiveForAutoRefresh.value && observer.isOnline()) {
              attemptReconnectRecovery()
            }
          }
        }
    }
  }

  companion object {
    private const val RECONNECT_SETTLE_DELAY_MS = 350L
  }

  private fun startLiveAutoRefresh() {
    if (!isActiveForAutoRefresh.value) return
    val initialInterval = autoRefreshIntervalMs() ?: 30_000L
    currentAutoRefreshIntervalMs = initialInterval
    autoRefreshJob?.cancel()
    autoRefreshJob = viewModelScope.launch {
      while (isActive) {
        val intervalMs = autoRefreshIntervalMs() ?: 30_000L
        currentAutoRefreshIntervalMs = intervalMs
        delay(intervalMs)
        if (!isActiveForAutoRefresh.value) break
        if (connectivityObserver?.isOnline() == false) continue
        val (match, _) = currentMatchAndLineup()
        if (isTerminalStatus(match?.status)) {
          break
        }
        val nowMs = repository.currentTimeMillis()
        val activeInterval = autoRefreshIntervalMs(nowMs) ?: continue
        val minGapMs = (activeInterval - 10_000L).coerceAtLeast(20_000L)
        val elapsedSinceAttempt = nowMs - lastDetailAttemptAtMs
        if (lastDetailAttemptAtMs > 0L && elapsedSinceAttempt in 0L until minGapMs) {
          continue
        }
        loadDetail(silent = true)
      }
    }
  }

  private fun resolvedLeagueSlug(): String {
    val fromMatch = when (val state = _uiState.value) {
      is MatchDetailUiState.Success -> state.data.match.leagueSlug
      is MatchDetailUiState.Loading -> state.previewMatch?.leagueSlug
      is MatchDetailUiState.Error -> state.previewMatch?.leagueSlug
    }
    val raw = fromMatch?.takeIf { it.isNotBlank() && it != "all" }
      ?: leagueSlug.takeIf { it.isNotBlank() }
      ?: "all"
    return LeagueCatalog.canonicalSlugOrSelf(raw).ifBlank { raw }
  }

  fun refresh() {
    loadDetail(silent = false, showRefreshingIndicator = true, forceRefresh = true)
    if (loadedStandingsSlug != null) {
      loadStandingsIfNeeded(forceRefresh = true)
    }
  }

  fun loadStandingsIfNeeded(forceRefresh: Boolean = false) {
    val targetSlug = resolvedLeagueSlug()
    if (!forceRefresh &&
      loadedStandingsSlug == targetSlug &&
      _standingsState.value is LeagueStandingsUiState.Success &&
      repository.isLeagueStandingsFresh(targetSlug)
    ) {
      return
    }
    val cached = if (!forceRefresh) repository.getCachedLeagueStandings(targetSlug) else null
    if (cached != null) {
      loadedStandingsSlug = targetSlug
      _standingsState.value = LeagueStandingsUiState.Success(cached)
      if (repository.isLeagueStandingsFresh(targetSlug)) {
        return
      }
    }
    if (!forceRefresh && standingsJob?.isActive == true && loadedStandingsSlug == targetSlug) {
      return
    }
    val token = ++standingsRequestToken
    standingsJob?.cancel()
    loadedStandingsSlug = targetSlug
    standingsJob = viewModelScope.launch {
      if (_standingsState.value !is LeagueStandingsUiState.Success) {
        _standingsState.value = LeagueStandingsUiState.Loading
      }
      val result = repository.getLeagueStandings(
        leagueSlug = targetSlug,
        forceRefresh = forceRefresh,
      )
      if (standingsRequestToken != token) return@launch
      _standingsState.value = result.fold(
        onSuccess = { LeagueStandingsUiState.Success(it) },
        onFailure = { error ->
          val current = _standingsState.value
          if (current is LeagueStandingsUiState.Success) {
            current
          } else {
            LeagueStandingsUiState.Error(error.localizedMessage ?: "Network error")
          }
        },
      )
    }
  }

  fun retryStandings() {
    loadStandingsIfNeeded(forceRefresh = true)
  }

  fun loadDetail(
    silent: Boolean = false,
    showRefreshingIndicator: Boolean = false,
    forceRefresh: Boolean = false,
    isReconnectRecovery: Boolean = false,
  ) {
    if (silent && !isReconnectRecovery && loadJob?.isActive == true) return
    val token = ++loadRequestToken
    val capturedDisconnectGen = disconnectGeneration
    lastDetailAttemptAtMs = repository.currentTimeMillis()
    loadJob?.cancel()
    loadJob = viewModelScope.launch {
      try {
        val cachedMatch = repository.getCachedMatch(eventId)
        val currentBefore = _uiState.value
        if (currentBefore is MatchDetailUiState.Success && showRefreshingIndicator) {
          _uiState.value = currentBefore.copy(isRefreshing = true)
        } else if (!silent && currentBefore !is MatchDetailUiState.Success) {
          _uiState.value = MatchDetailUiState.Loading(cachedMatch)
        }

        val result = repository.getMatchDetail(
          leagueSlug = leagueSlug,
          eventId = eventId,
          forceRefresh = forceRefresh,
        )
        if (loadRequestToken != token) return@launch
        lastDetailAttemptAtMs = repository.currentTimeMillis()
        _uiState.value = result.fold(
          onSuccess = { detail ->
            val prevErrors = (_uiState.value as? MatchDetailUiState.Success)?.refreshErrorCount ?: 0
            MatchDetailUiState.Success(
              data = detail,
              isRefreshing = false,
              refreshErrorCount = prevErrors,
            )
          },
          onFailure = { error ->
            val current = _uiState.value
            if (current is MatchDetailUiState.Success) {
              current.copy(
                isRefreshing = false,
                refreshErrorCount = if (showRefreshingIndicator || !silent) {
                  current.refreshErrorCount + 1
                } else {
                  current.refreshErrorCount
                },
              )
            } else {
              MatchDetailUiState.Error(
                message = error.localizedMessage ?: "Failed to load match details",
                previewMatch = cachedMatch,
              )
            }
          },
        )
        result.onSuccess { detail ->
          if (pendingReconnectRecovery &&
            capturedDisconnectGen == disconnectGeneration &&
            connectivityObserver?.isOnline() != false
          ) {
            pendingReconnectRecovery = false
          }
          if (isTerminalStatus(detail.match.status)) {
            autoRefreshJob?.cancel()
            autoRefreshJob = null
            currentAutoRefreshIntervalMs = 0L
          } else if (isActiveForAutoRefresh.value) {
            val neededInterval = autoRefreshIntervalMs()
            if (autoRefreshJob?.isActive != true ||
              (neededInterval != null && (currentAutoRefreshIntervalMs == 0L || neededInterval < currentAutoRefreshIntervalMs))
            ) {
              startLiveAutoRefresh()
            }
          }
        }
      } finally {
        if (loadRequestToken == token) {
          if (isReconnectRecovery || inFlightRecoveryDisconnectGen == capturedDisconnectGen) {
            inFlightRecoveryDisconnectGen = -1L
          }
          val current = _uiState.value
          if (current is MatchDetailUiState.Success && current.isRefreshing) {
            _uiState.value = current.copy(isRefreshing = false)
          }
        }
      }
    }
  }

  class Factory(
    private val repository: FootballRepository,
    private val leagueSlug: String,
    private val eventId: String,
    private val connectivityObserver: ConnectivityObserver? = null,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return MatchDetailViewModel(repository, leagueSlug, eventId, connectivityObserver) as T
    }
  }
}
