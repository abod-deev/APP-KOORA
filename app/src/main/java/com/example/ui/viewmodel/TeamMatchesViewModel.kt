package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.ArabicFootballTranslator
import com.example.data.remote.LeagueCatalog
import com.example.data.repository.FootballRepository
import com.example.domain.model.MatchDay
import com.example.domain.model.MatchFilter
import com.example.domain.model.MatchItem
import com.example.domain.model.MatchStatus
import com.example.domain.model.MatchStatusCounts
import com.example.domain.model.TeamCompetitionOption
import com.example.domain.model.TeamSeasonSchedule
import com.example.domain.model.TeamSeasonSummary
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

data class TeamDayMatchesGroup(
  val day: MatchDay,
  val headerLabel: String,
  val matches: List<MatchItem>,
)

sealed interface TeamMatchesUiState {
  data object Loading : TeamMatchesUiState
  data class Success(
    val schedule: TeamSeasonSchedule,
    val dayGroups: List<TeamDayMatchesGroup>,
    val competitions: List<TeamCompetitionOption>,
    val totalMatchesCount: Int,
    val counts: MatchStatusCounts,
    val seasonSummary: TeamSeasonSummary,
  ) : TeamMatchesUiState
  data class Error(val message: String) : TeamMatchesUiState
}

data class TeamMatchesScreenState(
  val teamId: String,
  val teamArabicName: String,
  val teamLogoUrl: String?,
  val selectedFilter: MatchFilter = MatchFilter.ALL,
  val selectedCompetitionSlug: String? = null,
  val searchQuery: String = "",
  val isRefreshing: Boolean = false,
  val uiState: TeamMatchesUiState = TeamMatchesUiState.Loading,
)

class TeamMatchesViewModel(
  private val repository: FootballRepository,
  private val teamId: String,
  teamArabicName: String,
  private val teamLogoUrl: String?,
  hintLeagueSlug: String,
) : ViewModel() {

  private val resolvedTeamArabicName: String = ArabicFootballTranslator.translateTeamName(
    rawName = teamArabicName,
    shortDisplayName = null,
  )
  private val resolvedHintLeagueSlug: String = LeagueCatalog.canonicalSlugOrSelf(hintLeagueSlug)
    .ifBlank { "all" }

  private val selectedFilter = MutableStateFlow(MatchFilter.ALL)
  private val selectedCompetitionSlug = MutableStateFlow<String?>(null)
  private val searchQuery = MutableStateFlow("")
  private val isRefreshing = MutableStateFlow(false)
  private val rawScheduleResult = MutableStateFlow<Result<TeamSeasonSchedule>?>(null)
  private var loadTeamJob: Job? = null
  private var loadTeamToken: Long = 0L

  val screenState: StateFlow<TeamMatchesScreenState> = combine(
    selectedFilter,
    selectedCompetitionSlug,
    searchQuery,
    isRefreshing,
    rawScheduleResult,
  ) { filter, compSlug, query, refreshing, result ->
    val today = MatchDay.today()
    val uiState = when {
      result == null -> TeamMatchesUiState.Loading
      result.isFailure -> TeamMatchesUiState.Error(
        result.exceptionOrNull()?.localizedMessage ?: "Network error",
      )
      else -> {
        val schedule = result.getOrThrow()
        val canonicalComp = compSlug?.let { LeagueCatalog.canonicalSlugOrSelf(it) }
        val compFiltered = if (canonicalComp == null) {
          schedule.matches
        } else {
          schedule.matches.filter {
            LeagueCatalog.canonicalSlugOrSelf(it.leagueSlug) == canonicalComp
          }
        }

        val counts = MatchStatusCounts(
          all = compFiltered.size,
          live = compFiltered.count { it.status == MatchStatus.LIVE },
          upcoming = compFiltered.count {
            it.status == MatchStatus.UPCOMING || it.status == MatchStatus.POSTPONED
          },
          finished = compFiltered.count { it.status == MatchStatus.FINISHED },
        )

        val statusFiltered = when (filter) {
          MatchFilter.ALL -> compFiltered
          MatchFilter.LIVE -> compFiltered.filter { it.status == MatchStatus.LIVE }
          MatchFilter.UPCOMING -> compFiltered.filter {
            it.status == MatchStatus.UPCOMING || it.status == MatchStatus.POSTPONED
          }
          MatchFilter.FINISHED -> compFiltered.filter { it.status == MatchStatus.FINISHED }
        }

        val trimmed = query.trim()
        val searchFiltered = if (trimmed.isEmpty()) {
          statusFiltered
        } else {
          statusFiltered.filter { match ->
            match.homeTeam.arabicName.contains(trimmed, ignoreCase = true) ||
              match.homeTeam.name.contains(trimmed, ignoreCase = true) ||
              match.awayTeam.arabicName.contains(trimmed, ignoreCase = true) ||
              match.awayTeam.name.contains(trimmed, ignoreCase = true) ||
              match.leagueArabicName.contains(trimmed, ignoreCase = true) ||
              match.leagueName.contains(trimmed, ignoreCase = true)
          }
        }

        val ordered = when (filter) {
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

        TeamMatchesUiState.Success(
          schedule = schedule,
          dayGroups = groupMatchesByDay(ordered, today),
          competitions = schedule.competitions,
          totalMatchesCount = schedule.matches.size,
          counts = counts,
          seasonSummary = computeSeasonSummary(compFiltered),
        )
      }
    }

    val resolvedSchedule = result?.getOrNull()
    TeamMatchesScreenState(
      teamId = teamId,
      teamArabicName = resolvedSchedule?.teamArabicName?.ifBlank { resolvedTeamArabicName } ?: resolvedTeamArabicName,
      teamLogoUrl = resolvedSchedule?.teamLogoUrl ?: teamLogoUrl,
      selectedFilter = filter,
      selectedCompetitionSlug = compSlug,
      searchQuery = query,
      isRefreshing = refreshing,
      uiState = uiState,
    )
  }.flowOn(Dispatchers.Default).stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = TeamMatchesScreenState(
      teamId = teamId,
      teamArabicName = resolvedTeamArabicName,
      teamLogoUrl = teamLogoUrl,
    ),
  )

  init {
    loadTeamSeason(forceRefresh = false)
  }

  fun selectFilter(filter: MatchFilter) {
    selectedFilter.value = filter
  }

  fun selectCompetition(leagueSlug: String?) {
    selectedCompetitionSlug.value = leagueSlug?.let { LeagueCatalog.canonicalSlugOrSelf(it) }
  }

  fun updateSearchQuery(query: String) {
    searchQuery.value = query
  }

  fun refresh() {
    loadTeamSeason(forceRefresh = true)
  }

  private fun loadTeamSeason(forceRefresh: Boolean) {
    val token = ++loadTeamToken
    loadTeamJob?.cancel()
    if (!forceRefresh) {
      isRefreshing.value = false
    }
    loadTeamJob = viewModelScope.launch {
      try {
        if (!forceRefresh) {
          val cached = repository.getCachedTeamSeason(teamId)
          if (cached != null) {
            rawScheduleResult.value = Result.success(cached)
            if (repository.isTeamSeasonFresh(teamId)) return@launch
          }
        }

        val hasCached = !forceRefresh && rawScheduleResult.value?.isSuccess == true
        if (forceRefresh) {
          isRefreshing.value = true
        } else if (!hasCached) {
          rawScheduleResult.value = null
        }
        val result = repository.getTeamSeasonMatches(
          teamId = teamId,
          hintLeagueSlug = resolvedHintLeagueSlug,
          teamArabicName = resolvedTeamArabicName,
          teamLogoUrl = teamLogoUrl,
          forceRefresh = forceRefresh,
        )
        if (loadTeamToken != token) return@launch
        if (result.isSuccess || rawScheduleResult.value?.isSuccess != true) {
          rawScheduleResult.value = result
        }
      } finally {
        if (loadTeamToken == token) {
          isRefreshing.value = false
        }
      }
    }
  }

  private fun groupMatchesByDay(
    matches: List<MatchItem>,
    today: MatchDay,
  ): List<TeamDayMatchesGroup> {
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
      TeamDayMatchesGroup(
        day = day,
        headerLabel = day.fullArabicHeader(today),
        matches = dayMatches,
      )
    }
  }

  private fun computeSeasonSummary(matches: List<MatchItem>): TeamSeasonSummary {
    var played = 0
    var wins = 0
    var draws = 0
    var losses = 0
    var goalsFor = 0
    var goalsAgainst = 0

    matches.forEach { match ->
      if (match.status != MatchStatus.FINISHED) return@forEach
      val homeScore = match.homeTeam.score ?: return@forEach
      val awayScore = match.awayTeam.score ?: return@forEach
      val isHome = when {
        match.homeTeam.id == teamId -> true
        match.awayTeam.id == teamId -> false
        match.homeTeam.arabicName == resolvedTeamArabicName -> true
        match.awayTeam.arabicName == resolvedTeamArabicName -> false
        else -> return@forEach
      }
      val gf = if (isHome) homeScore else awayScore
      val ga = if (isHome) awayScore else homeScore
      played++
      goalsFor += gf
      goalsAgainst += ga
      when {
        gf > ga -> wins++
        gf == ga -> draws++
        else -> losses++
      }
    }

    return TeamSeasonSummary(
      played = played,
      wins = wins,
      draws = draws,
      losses = losses,
      goalsFor = goalsFor,
      goalsAgainst = goalsAgainst,
    )
  }

  class Factory(
    private val repository: FootballRepository,
    private val teamId: String,
    private val teamArabicName: String,
    private val teamLogoUrl: String?,
    private val hintLeagueSlug: String,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return TeamMatchesViewModel(
        repository = repository,
        teamId = teamId,
        teamArabicName = teamArabicName,
        teamLogoUrl = teamLogoUrl,
        hintLeagueSlug = hintLeagueSlug,
      ) as T
    }
  }
}
