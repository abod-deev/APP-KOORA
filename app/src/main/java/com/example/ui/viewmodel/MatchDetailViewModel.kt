package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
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
) : ViewModel() {

  private val _uiState = MutableStateFlow<MatchDetailUiState>(
    repository.getCachedMatchDetail(eventId)?.let { MatchDetailUiState.Success(it) }
      ?: MatchDetailUiState.Loading(repository.getCachedMatch(eventId)),
  )
  val uiState: StateFlow<MatchDetailUiState> = _uiState.asStateFlow()

  private val _standingsState = MutableStateFlow<LeagueStandingsUiState>(LeagueStandingsUiState.Loading)
  val standingsState: StateFlow<LeagueStandingsUiState> = _standingsState.asStateFlow()

  private var loadJob: Job? = null
  private var loadRequestToken: Long = 0L
  private var autoRefreshJob: Job? = null
  private var standingsJob: Job? = null
  private var loadedStandingsSlug: String? = null

  init {
    val cachedDetail = repository.getCachedMatchDetail(eventId)
    val detailTtl = repository.recommendedDetailTtlMs(cachedDetail)
    val needsRefresh = cachedDetail == null ||
      cachedDetail.match.status == MatchStatus.LIVE ||
      !repository.isMatchDetailFresh(eventId, ttlMs = detailTtl)
    if (needsRefresh) {
      loadDetail(silent = cachedDetail != null)
    }
    val initialStatus = cachedDetail?.match?.status
    if (initialStatus != MatchStatus.FINISHED && initialStatus != MatchStatus.POSTPONED) {
      startLiveAutoRefresh()
    }
  }

  private fun startLiveAutoRefresh() {
    autoRefreshJob?.cancel()
    autoRefreshJob = viewModelScope.launch {
      while (isActive) {
        delay(30_000L)
        val (match, lineupStatus) = when (val state = _uiState.value) {
          is MatchDetailUiState.Success -> state.data.match to state.data.lineupStatus
          is MatchDetailUiState.Loading -> state.previewMatch to LineupStatus.NONE
          is MatchDetailUiState.Error -> state.previewMatch to LineupStatus.NONE
        }
        val status = match?.status
        if (status == MatchStatus.FINISHED || status == MatchStatus.POSTPONED) {
          break
        }
        val nowMs = System.currentTimeMillis()
        val isWithinOfficialLineupWindow = status == MatchStatus.UPCOMING &&
          match.epochMillis > 0L &&
          match.epochMillis <= nowMs + 75 * 60_000L &&
          lineupStatus != LineupStatus.OFFICIAL
        val isLiveOrStarting = status == MatchStatus.LIVE ||
          (status == MatchStatus.UPCOMING && match.epochMillis > 0L && match.epochMillis <= nowMs + 60_000L) ||
          isWithinOfficialLineupWindow
        if (isLiveOrStarting) {
          loadDetail(silent = true)
        }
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
      _standingsState.value is LeagueStandingsUiState.Success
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
  ) {
    if (silent && loadJob?.isActive == true) return
    val token = ++loadRequestToken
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
        _uiState.value = result.fold(
          onSuccess = { detail ->
            if (detail.match.status == MatchStatus.FINISHED ||
              detail.match.status == MatchStatus.POSTPONED
            ) {
              autoRefreshJob?.cancel()
              autoRefreshJob = null
            }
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
      } finally {
        if (loadRequestToken == token) {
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
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return MatchDetailViewModel(repository, leagueSlug, eventId) as T
    }
  }
}
