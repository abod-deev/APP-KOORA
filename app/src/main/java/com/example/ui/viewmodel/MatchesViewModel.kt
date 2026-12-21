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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
) : ViewModel() {

  private val selectedDate = MutableStateFlow(MatchDay.today())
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

  private var loadMatchesJob: Job? = null
  private var loadMatchesToken: Long = 0L
  private var loadTodayJob: Job? = null
  private var loadTodayToken: Long = 0L
  private var loadLiveJob: Job? = null
  private var loadLiveToken: Long = 0L
  private var refreshLiveTodayJob: Job? = null
  private var refreshLiveTodayToken: Long = 0L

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
    val today = MatchDay.today()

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
      startOnlineSession()
    }
    startLiveAutoRefreshLoop()
    observeConnectivityForGate()
  }

  private fun startOnlineSession() {
    loadMatches(day = selectedDate.value, forceRefresh = false)
    if (selectedDate.value != MatchDay.today()) {
      loadTodayMatchesIfNeeded(forceRefresh = false)
    }
    loadLiveMatches(forceRefresh = false)
    if (repository.shouldWarmUpOnLaunch) {
      viewModelScope.launch {
        val preferred = runCatching {
          val prefs = prefFlows.first()
          (prefs.leagueOrder + LeagueCatalog.topPresetSlugs).distinct()
        }.getOrDefault(LeagueCatalog.topPresetSlugs.toList())
        repository.warmUpCacheOnLaunch(
          referenceToday = MatchDay.today(),
          preferredLeagueSlugs = preferred,
        )
      }
    }
  }

  private fun observeConnectivityForGate() {
    val observer = connectivityObserver ?: return
    viewModelScope.launch {
      observer.observeIsOnline().collect { online ->
        if (online && !hasOpenedOnline.value) {
          hasOpenedOnline.value = true
          requiresOnlineConnection.value = false
          isCheckingConnection.value = false
          startOnlineSession()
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
        startOnlineSession()
      } else {
        delay(250L)
        val rechecked = connectivityObserver.isOnline()
        if (rechecked) {
          hasOpenedOnline.value = true
          requiresOnlineConnection.value = false
          startOnlineSession()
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
    if (todayMatchesResult.value == null && day != MatchDay.today()) {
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
    loadMatches(day = selectedDate.value, forceRefresh = true)
    if (selectedDate.value == MatchDay.today()) {
      loadLiveMatches(forceRefresh = true)
    } else if (todayMatchesResult.value == null) {
      loadTodayMatchesIfNeeded(forceRefresh = false)
    }
  }

  fun refreshLiveToday() {
    val today = MatchDay.today()
    val token = ++refreshLiveTodayToken
    refreshLiveTodayJob?.cancel()
    isRefreshingLive.value = true
    refreshLiveTodayJob = viewModelScope.launch {
      try {
        val existingToday = todayMatchesResult.value?.getOrNull()
        val (liveResultDeferred, result) = coroutineScope {
          val liveDef = async {
            repository.getLiveMatches(forceRefresh = true, referenceToday = today)
          }
          val todayDef = async {
            if (existingToday.isNullOrEmpty()) {
              repository.getMatchesForDate(day = today, forceRefresh = true)
            } else {
              repository.refreshLiveMatches(day = today)
            }
          }
          liveDef.await() to todayDef.await()
        }
        if (refreshLiveTodayToken != token) return@launch
        if (liveResultDeferred.isSuccess || liveMatchesResult.value?.isSuccess != true) {
          liveMatchesResult.value = liveResultDeferred
        }
        if (result.isSuccess || todayMatchesResult.value?.isSuccess != true) {
          todayMatchesResult.value = result
        }
        if (selectedDate.value == today && result.isSuccess) {
          rawMatchesState.value = DayMatchesPayload(today, result)
        }
        liveResultDeferred.getOrNull()?.let { syncFavoriteTeamsMetadata(it) }
        result.getOrNull()?.let { syncFavoriteTeamsMetadata(it) }
      } finally {
        if (refreshLiveTodayToken == token) {
          isRefreshingLive.value = false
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
    val resolved = mutableListOf<FavoriteTeamInfo>()
    val seen = HashSet<String>()
    matches.forEach { match ->
      if (match.homeTeam.id in currentFavIds && seen.add(match.homeTeam.id)) {
        resolved += FavoriteTeamInfo(
          id = match.homeTeam.id,
          arabicName = match.homeTeam.arabicName,
          logoUrl = match.homeTeam.logoUrl,
        )
      }
      if (match.awayTeam.id in currentFavIds && seen.add(match.awayTeam.id)) {
        resolved += FavoriteTeamInfo(
          id = match.awayTeam.id,
          arabicName = match.awayTeam.arabicName,
          logoUrl = match.awayTeam.logoUrl,
        )
      }
    }
    if (resolved.isNotEmpty()) {
      viewModelScope.launch {
        preferencesRepository.cacheFavoriteTeamsMeta(resolved)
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
    val today = MatchDay.today()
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
    val today = MatchDay.today()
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
    val today = MatchDay.today()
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
      if (result.isSuccess || liveMatchesResult.value?.isSuccess != true) {
        liveMatchesResult.value = result
      }
      result.getOrNull()?.let { syncFavoriteTeamsMetadata(it) }
    }
  }

  private fun startLiveAutoRefreshLoop() {
    viewModelScope.launch {
      while (isActive) {
        delay(45_000L)
        if (!hasOpenedOnline.value || connectivityObserver?.isOnline() == false) continue
        val today = MatchDay.today()
        val matches = todayMatchesResult.value?.getOrNull().orEmpty()
        val liveNow = liveMatchesResult.value?.getOrNull().orEmpty()
        val nowMs = System.currentTimeMillis()
        val hasActiveOrImminent = liveNow.isNotEmpty() || matches.any {
          it.status == MatchStatus.LIVE ||
            (it.status == MatchStatus.UPCOMING &&
              it.epochMillis in (nowMs - 600_000L)..(nowMs + 1_200_000L))
        }
        if (hasActiveOrImminent) {
          val liveRes = repository.getLiveMatches(forceRefresh = true, referenceToday = today)
          if (liveRes.isSuccess) {
            liveMatchesResult.value = liveRes
          }
          val result = repository.refreshLiveMatches(day = today)
          if (result.isSuccess) {
            todayMatchesResult.value = result
            if (selectedDate.value == today) {
              rawMatchesState.value = DayMatchesPayload(today, result)
            }
          }
        }
      }
    }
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
