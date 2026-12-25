package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.LeagueCatalog
import com.example.data.repository.FootballRepository
import com.example.domain.model.LeagueSeasonSchedule
import com.example.domain.model.LeagueStandingsData
import com.example.domain.model.MatchDay
import com.example.domain.model.MatchFilter
import com.example.domain.model.MatchItem
import com.example.domain.model.MatchStatus
import com.example.domain.model.MatchStatusCounts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

enum class LeagueSection {
  MATCHES,
  STANDINGS,
}

data class LeagueDayMatchesGroup(
  val day: MatchDay,
  val headerLabel: String,
  val matches: List<MatchItem>,
)

sealed interface LeagueMatchesUiState {
  data object Loading : LeagueMatchesUiState
  data class Success(
    val schedule: LeagueSeasonSchedule,
    val dayGroups: List<LeagueDayMatchesGroup>,
    val counts: MatchStatusCounts,
  ) : LeagueMatchesUiState
  data class Error(val message: String) : LeagueMatchesUiState
}

sealed interface LeagueStandingsUiState {
  data object Loading : LeagueStandingsUiState
  data class Success(val data: LeagueStandingsData) : LeagueStandingsUiState
  data class Error(val message: String) : LeagueStandingsUiState
}

data class LeagueMatchesScreenState(
  val leagueSlug: String,
  val leagueName: String,
  val leagueLogoUrl: String?,
  val selectedSection: LeagueSection = LeagueSection.MATCHES,
  val selectedFilter: MatchFilter = MatchFilter.ALL,
  val searchQuery: String = "",
  val isRefreshing: Boolean = false,
  val uiState: LeagueMatchesUiState = LeagueMatchesUiState.Loading,
  val standingsUiState: LeagueStandingsUiState = LeagueStandingsUiState.Loading,
)

private data class LeagueViewControls(
  val section: LeagueSection,
  val filter: MatchFilter,
  val query: String,
  val refreshing: Boolean,
)

class LeagueMatchesViewModel(
  private val repository: FootballRepository,
  leagueSlug: String,
  leagueName: String,
  leagueLogoUrl: String?,
) : ViewModel() {

  private val resolvedLeagueSlug: String = LeagueCatalog.canonicalSlugOrSelf(leagueSlug)
    .ifBlank { leagueSlug }
  private val resolvedLeagueName: String = LeagueCatalog.arabicLeagueName(resolvedLeagueSlug, leagueName)
  private val resolvedLeagueLogoUrl: String? = leagueLogoUrl ?: LeagueCatalog.fallbackLeagueLogoUrl(resolvedLeagueSlug)

  private val selectedSection = MutableStateFlow(LeagueSection.MATCHES)
  private val selectedFilter = MutableStateFlow(MatchFilter.ALL)
  private val searchQuery = MutableStateFlow("")
  private val isRefreshingSeason = MutableStateFlow(false)
  private val isRefreshingStandings = MutableStateFlow(false)
  private val rawScheduleResult = MutableStateFlow<Result<LeagueSeasonSchedule>?>(null)
  private val rawStandingsResult = MutableStateFlow<Result<LeagueStandingsData>?>(null)

  private var seasonJob: Job? = null
  private var seasonRequestToken: Long = 0L
  private var standingsJob: Job? = null
  private var standingsRequestToken: Long = 0L

  private val refreshingFlow = combine(
    isRefreshingSeason,
    isRefreshingStandings,
  ) { seasonRefreshing, standingsRefreshing ->
    seasonRefreshing || standingsRefreshing
  }

  private val controlsFlow = combine(
    selectedSection,
    selectedFilter,
    searchQuery,
    refreshingFlow,
  ) { section, filter, query, refreshing ->
    LeagueViewControls(
      section = section,
      filter = filter,
      query = query,
      refreshing = refreshing,
    )
  }

  val screenState: StateFlow<LeagueMatchesScreenState> = combine(
    controlsFlow,
    rawScheduleResult,
    rawStandingsResult,
    repository.leagueLogosVersion,
  ) { controls, scheduleResult, standingsResult, _ ->
    val today = MatchDay.today()
    val uiState = when {
      scheduleResult == null -> LeagueMatchesUiState.Loading
      scheduleResult.isFailure -> LeagueMatchesUiState.Error(
        scheduleResult.exceptionOrNull()?.localizedMessage ?: "Network error",
      )
      else -> {
        val schedule = scheduleResult.getOrThrow()
        val allMatches = schedule.matches
        val counts = MatchStatusCounts(
          all = allMatches.size,
          live = allMatches.count { it.status == MatchStatus.LIVE },
          upcoming = allMatches.count {
            it.status == MatchStatus.UPCOMING || it.status == MatchStatus.POSTPONED
          },
          finished = allMatches.count { it.status == MatchStatus.FINISHED },
        )

        val statusFiltered = when (controls.filter) {
          MatchFilter.ALL -> allMatches
          MatchFilter.LIVE -> allMatches.filter { it.status == MatchStatus.LIVE }
          MatchFilter.UPCOMING -> allMatches.filter {
            it.status == MatchStatus.UPCOMING || it.status == MatchStatus.POSTPONED
          }
          MatchFilter.FINISHED -> allMatches.filter { it.status == MatchStatus.FINISHED }
        }

        val trimmed = controls.query.trim()
        val searchFiltered = if (trimmed.isEmpty()) {
          statusFiltered
        } else {
          statusFiltered.filter { match ->
            match.homeTeam.arabicName.contains(trimmed, ignoreCase = true) ||
              match.homeTeam.name.contains(trimmed, ignoreCase = true) ||
              match.awayTeam.arabicName.contains(trimmed, ignoreCase = true) ||
              match.awayTeam.name.contains(trimmed, ignoreCase = true)
          }
        }

        val ordered = when (controls.filter) {
          MatchFilter.FINISHED -> searchFiltered.sortedByDescending { it.epochMillis }
          MatchFilter.LIVE,
          MatchFilter.UPCOMING -> searchFiltered.sortedBy { it.epochMillis }
          MatchFilter.ALL -> {
            val live = searchFiltered
              .filter { it.status == MatchStatus.LIVE }
              .sortedBy { it.epochMillis }
            val suspended = searchFiltered
              .filter { it.status == MatchStatus.SUSPENDED }
              .sortedBy { it.epochMillis }
            val upcoming = searchFiltered
              .filter { it.status == MatchStatus.UPCOMING || it.status == MatchStatus.POSTPONED }
              .sortedBy { it.epochMillis }
            val finished = searchFiltered
              .filter { it.status == MatchStatus.FINISHED }
              .sortedByDescending { it.epochMillis }
            val other = searchFiltered
              .filter {
                it.status == MatchStatus.ABANDONED ||
                  it.status == MatchStatus.CANCELED ||
                  it.status == MatchStatus.UNKNOWN
              }
              .sortedByDescending { it.epochMillis }
            (live + suspended + upcoming + finished + other).distinctBy { it.id }
          }
        }

        val dayGroups = groupMatchesByDay(ordered, today)

        LeagueMatchesUiState.Success(
          schedule = schedule,
          dayGroups = dayGroups,
          counts = counts,
        )
      }
    }

    val standingsUiState = when {
      standingsResult == null -> LeagueStandingsUiState.Loading
      standingsResult.isFailure -> LeagueStandingsUiState.Error(
        standingsResult.exceptionOrNull()?.localizedMessage ?: "Network error",
      )
      else -> LeagueStandingsUiState.Success(standingsResult.getOrThrow())
    }

    val resolvedSchedule = scheduleResult?.getOrNull()
    val resolvedStandings = standingsResult?.getOrNull()
    LeagueMatchesScreenState(
      leagueSlug = resolvedLeagueSlug,
      leagueName = resolvedSchedule?.leagueArabicName ?: resolvedStandings?.leagueArabicName ?: resolvedLeagueName,
      leagueLogoUrl = resolvedSchedule?.leagueLogoUrl
        ?: resolvedStandings?.leagueLogoUrl
        ?: resolvedLeagueLogoUrl
        ?: LeagueCatalog.fallbackLeagueLogoUrl(resolvedLeagueSlug),
      selectedSection = controls.section,
      selectedFilter = controls.filter,
      searchQuery = controls.query,
      isRefreshing = controls.refreshing,
      uiState = uiState,
      standingsUiState = standingsUiState,
    )
  }.flowOn(Dispatchers.Default).stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = LeagueMatchesScreenState(
      leagueSlug = resolvedLeagueSlug,
      leagueName = resolvedLeagueName,
      leagueLogoUrl = resolvedLeagueLogoUrl,
    ),
  )

  init {
    loadSeason(forceRefresh = false)
  }

  fun selectSection(section: LeagueSection) {
    selectedSection.value = section
    if (section == LeagueSection.STANDINGS && rawStandingsResult.value == null) {
      loadStandings(forceRefresh = false)
    }
  }

  fun selectFilter(filter: MatchFilter) {
    selectedFilter.value = filter
  }

  fun updateSearchQuery(query: String) {
    searchQuery.value = query
  }

  fun refresh() {
    if (selectedSection.value == LeagueSection.STANDINGS) {
      loadStandings(forceRefresh = true)
    } else {
      loadSeason(forceRefresh = true)
      if (rawStandingsResult.value != null) {
        loadStandings(forceRefresh = true)
      }
    }
  }

  fun retryStandings() {
    loadStandings(forceRefresh = true)
  }

  private fun loadSeason(forceRefresh: Boolean) {
    val token = ++seasonRequestToken
    seasonJob?.cancel()
    if (!forceRefresh) {
      isRefreshingSeason.value = false
    }
    seasonJob = viewModelScope.launch {
      try {
        if (!forceRefresh) {
          val cached = repository.getCachedLeagueSeason(resolvedLeagueSlug)
          if (cached != null) {
            rawScheduleResult.value = Result.success(cached)
            if (repository.isLeagueSeasonFresh(resolvedLeagueSlug)) return@launch
          }
        }

        val hasCached = !forceRefresh && rawScheduleResult.value?.isSuccess == true
        if (forceRefresh) {
          isRefreshingSeason.value = true
        } else if (!hasCached) {
          rawScheduleResult.value = null
        }
        val result = repository.getLeagueSeasonMatches(
          leagueSlug = resolvedLeagueSlug,
          forceRefresh = forceRefresh,
          onPreliminarySchedule = { prelim ->
            if (seasonRequestToken != token) return@getLeagueSeasonMatches
            if (!forceRefresh || rawScheduleResult.value?.isSuccess != true) {
              rawScheduleResult.value = Result.success(prelim)
            }
          },
        )
        if (seasonRequestToken != token) return@launch
        if (result.isSuccess || rawScheduleResult.value?.isSuccess != true) {
          rawScheduleResult.value = result
        }
      } finally {
        if (seasonRequestToken == token) {
          isRefreshingSeason.value = false
        }
      }
    }
  }

  private fun loadStandings(forceRefresh: Boolean) {
    val token = ++standingsRequestToken
    standingsJob?.cancel()
    if (!forceRefresh) {
      isRefreshingStandings.value = false
    }
    standingsJob = viewModelScope.launch {
      try {
        if (!forceRefresh) {
          val cached = repository.getCachedLeagueStandings(resolvedLeagueSlug)
          if (cached != null) {
            rawStandingsResult.value = Result.success(cached)
            if (repository.isLeagueStandingsFresh(resolvedLeagueSlug)) return@launch
          }
        }

        val hasCached = !forceRefresh && rawStandingsResult.value?.isSuccess == true
        if (forceRefresh) {
          isRefreshingStandings.value = true
        } else if (!hasCached) {
          rawStandingsResult.value = null
        }
        val result = repository.getLeagueStandings(
          leagueSlug = resolvedLeagueSlug,
          forceRefresh = forceRefresh,
        )
        if (standingsRequestToken != token) return@launch
        if (result.isSuccess || rawStandingsResult.value?.isSuccess != true) {
          rawStandingsResult.value = result
        }
      } finally {
        if (standingsRequestToken == token) {
          isRefreshingStandings.value = false
        }
      }
    }
  }

  private fun groupMatchesByDay(
    matches: List<MatchItem>,
    today: MatchDay,
  ): List<LeagueDayMatchesGroup> {
    if (matches.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<MatchDay, MutableList<MatchItem>>()
    val cal = Calendar.getInstance(MatchDay.MAKKAH_TIMEZONE)
    val fallbackMillis = today.toUtcMillis()
    matches.forEach { match ->
      cal.timeInMillis = if (match.epochMillis > 0L) match.epochMillis else fallbackMillis
      val day = MatchDay.fromCalendar(cal)
      grouped.getOrPut(day) { mutableListOf() }.add(match)
    }
    return grouped.entries.map { (day, dayMatches) ->
      LeagueDayMatchesGroup(
        day = day,
        headerLabel = day.fullArabicHeader(today),
        matches = dayMatches,
      )
    }
  }

  class Factory(
    private val repository: FootballRepository,
    private val leagueSlug: String,
    private val leagueName: String,
    private val leagueLogoUrl: String?,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return LeagueMatchesViewModel(repository, leagueSlug, leagueName, leagueLogoUrl) as T
    }
  }
}
