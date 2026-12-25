package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModelStore
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.ConnectivityObserver
import com.example.data.remote.EspnMatchSummaryResponse
import com.example.data.remote.EspnScheduleScoreDto
import com.example.data.remote.EspnScoreboardResponse
import com.example.data.remote.EspnSoccerApi
import com.example.data.remote.EspnStandingsChildDto
import com.example.data.remote.EspnStandingsEntryDto
import com.example.data.remote.EspnStandingsResponse
import com.example.data.remote.EspnStandingsStatDto
import com.example.data.remote.EspnStandingsTableDto
import com.example.data.remote.EspnTeamDto
import com.example.data.remote.EspnTeamScheduleCompetitionDto
import com.example.data.remote.EspnTeamScheduleCompetitorDto
import com.example.data.remote.EspnTeamScheduleEventDto
import com.example.data.remote.EspnTeamScheduleResponse
import com.example.data.remote.EspnCompetitionDto
import com.example.data.remote.EspnCompetitorDto
import com.example.data.remote.EspnEventDto
import com.example.data.remote.EspnLeagueDto
import com.example.data.remote.EspnStatusDto
import com.example.data.remote.EspnStatusTypeDto
import com.example.data.remote.EspnSummaryHeaderDto
import com.example.data.repository.FootballRepository
import com.example.domain.model.MatchDay
import com.example.domain.model.MatchFilter
import com.example.domain.model.MatchItem
import com.example.domain.model.MatchShareFormatter
import com.example.domain.model.MatchStatus
import com.example.domain.model.TeamInfo
import com.example.ui.viewmodel.LeagueMatchesUiState
import com.example.ui.viewmodel.LeagueMatchesViewModel
import com.example.ui.viewmodel.LeagueSection
import com.example.ui.viewmodel.LeagueStandingsUiState
import com.example.ui.viewmodel.MatchDetailUiState
import com.example.ui.viewmodel.MatchDetailViewModel
import com.example.ui.viewmodel.MatchesUiState
import com.example.ui.viewmodel.MatchesViewModel
import com.example.ui.viewmodel.TeamMatchesUiState
import com.example.ui.viewmodel.TeamMatchesViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class MalaebViewModelsAndUiLogicTest {

  companion object {
    private val testDispatcher = UnconfinedTestDispatcher()

    @JvmStatic
    @BeforeClass
    fun setUpClass() {
      Dispatchers.setMain(testDispatcher)
    }

    @JvmStatic
    @AfterClass
    fun tearDownClass() {
      Dispatchers.resetMain()
    }
  }

  private fun sampleMatch(
    id: String = "m100",
    status: MatchStatus = MatchStatus.LIVE,
    homeScore: Int? = 2,
    awayScore: Int? = 1,
    minuteDisplay: String = "67'",
    venueName: String? = "سانتياغو برنابيو",
    venueCity: String? = "مدريد",
  ): MatchItem {
    return MatchItem(
      id = id,
      leagueSlug = "esp.1",
      leagueName = "LaLiga",
      leagueArabicName = "الدوري الإسباني",
      leagueLogoUrl = null,
      dateIso = "2026-12-01T19:00Z",
      epochMillis = 1_796_151_600_000L,
      kickoffTimeFormatted = "10:00 مساءً",
      status = status,
      statusCode = "STATUS_IN_PROGRESS",
      minuteDisplay = minuteDisplay,
      venueName = venueName,
      venueCity = venueCity,
      homeTeam = TeamInfo(
        id = "86",
        name = "Real Madrid",
        arabicName = "ريال مدريد",
        abbreviation = "RMA",
        logoUrl = null,
        score = homeScore,
        isWinner = false,
        record = null,
      ),
      awayTeam = TeamInfo(
        id = "83",
        name = "Barcelona",
        arabicName = "برشلونة",
        abbreviation = "BAR",
        logoUrl = null,
        score = awayScore,
        isWinner = false,
        record = null,
      ),
    )
  }

  @Test
  fun `MatchShareFormatter formats live, upcoming, finished, and postponed matches cleanly`() {
    val liveText = MatchShareFormatter.formatMatchSummary(
      match = sampleMatch(status = MatchStatus.LIVE, homeScore = 2, awayScore = 1, minuteDisplay = "67'"),
      roundLabel = "الجولة 15",
    )
    assertTrue(liveText.contains("الدوري الإسباني • الجولة 15"))
    assertTrue(liveText.contains("ريال مدريد 2 - 1 برشلونة (67')"))
    assertTrue(liveText.contains("الملعب: سانتياغو برنابيو، مدريد"))
    assertTrue(liveText.contains("عبر تطبيق ملاعب"))

    val upcomingText = MatchShareFormatter.formatMatchSummary(
      match = sampleMatch(
        status = MatchStatus.UPCOMING,
        homeScore = null,
        awayScore = null,
        venueName = null,
        venueCity = null,
      ),
    )
    assertTrue(upcomingText.contains("ريال مدريد × برشلونة • 10:00 مساءً (بتوقيت مكة)"))
    assertFalse(upcomingText.contains("الملعب:"))

    val postponedText = MatchShareFormatter.formatMatchSummary(
      match = sampleMatch(status = MatchStatus.POSTPONED, homeScore = null, awayScore = null),
    )
    assertTrue(postponedText.contains("ريال مدريد × برشلونة (مؤجلة)"))
  }

  @Test
  fun `MatchDay shortDayLabel and plusDays and daysUntil stay consistent for QuickDateStrip`() {
    val today = MatchDay(2026, 12, 6)
    assertEquals("اليوم", today.shortDayLabel(today))
    assertEquals("أمس", today.plusDays(-1).shortDayLabel(today))
    assertEquals("غداً", today.plusDays(1).shortDayLabel(today))
    assertEquals(2, today.daysUntil(today.plusDays(2)))
    assertEquals(-2, today.daysUntil(today.plusDays(-2)))
    assertEquals("06/12", today.dayMonthNumeric())
  }

  private class ConfigurableFakeApi : EspnSoccerApi {
    var shouldFailSummary = false
    var shouldFailStandings = false
    var shouldFailSchedule = false
    var summaryHomeScore = "1"
    var standingsRequestedCount = 0

    override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
      if (shouldFailSchedule) throw IOException("Schedule offline")
      if (league != "esp.1") return EspnScoreboardResponse()
      return EspnScoreboardResponse(
        leagues = listOf(EspnLeagueDto(id = "esp.1", name = "LaLiga", slug = "esp.1")),
        events = listOf(
          EspnEventDto(
            id = "ev_1",
            date = "2026-12-01T18:00Z",
            competitions = listOf(
              EspnCompetitionDto(
                id = "ev_1",
                status = EspnStatusDto(
                  displayClock = "FT",
                  type = EspnStatusTypeDto(state = "post", completed = true),
                ),
                competitors = listOf(
                  EspnCompetitorDto(
                    homeAway = "home",
                    score = "2",
                    winner = true,
                    team = EspnTeamDto(id = "86", displayName = "Real Madrid", abbreviation = "RMA"),
                  ),
                  EspnCompetitorDto(
                    homeAway = "away",
                    score = "0",
                    winner = false,
                    team = EspnTeamDto(id = "83", displayName = "Barcelona", abbreviation = "BAR"),
                  ),
                ),
              ),
            ),
          ),
        ),
      )
    }

    override suspend fun getLeagueScoreboard(
      league: String,
      dates: String?,
      limit: Int?,
    ): EspnScoreboardResponse = getScoreboard(league, dates.orEmpty())

    override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
      if (shouldFailSummary) throw IOException("Simulated network outage")
      return EspnMatchSummaryResponse(
        header = EspnSummaryHeaderDto(
          id = eventId,
          competitions = listOf(
            EspnCompetitionDto(
              id = eventId,
              date = "2026-12-01T18:00Z",
              status = EspnStatusDto(
                displayClock = "FT",
                type = EspnStatusTypeDto(state = "post", completed = true),
              ),
              competitors = listOf(
                EspnCompetitorDto(
                  homeAway = "home",
                  score = summaryHomeScore,
                  winner = true,
                  team = EspnTeamDto(id = "86", displayName = "Real Madrid", abbreviation = "RMA"),
                ),
                EspnCompetitorDto(
                  homeAway = "away",
                  score = "0",
                  winner = false,
                  team = EspnTeamDto(id = "83", displayName = "Barcelona", abbreviation = "BAR"),
                ),
              ),
            ),
          ),
          league = EspnLeagueDto(id = "esp.1", name = "LaLiga", slug = "esp.1"),
        ),
      )
    }

    override suspend fun getTeamSchedule(
      league: String,
      teamId: String,
      fixture: Boolean?,
    ): EspnTeamScheduleResponse {
      if (shouldFailSchedule) throw IOException("Team schedule offline")
      if (league != "esp.1" || fixture == true) return EspnTeamScheduleResponse()
      return EspnTeamScheduleResponse(
        events = listOf(
          EspnTeamScheduleEventDto(
            id = "ts_1",
            date = "2026-11-20T18:00Z",
            league = EspnLeagueDto(id = "15", name = "LaLiga", slug = "esp.1"),
            competitions = listOf(
              EspnTeamScheduleCompetitionDto(
                id = "ts_1",
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "post", completed = true)),
                competitors = listOf(
                  EspnTeamScheduleCompetitorDto(
                    homeAway = "home",
                    winner = true,
                    score = EspnScheduleScoreDto(3),
                    team = EspnTeamDto(id = "86", displayName = "Real Madrid", abbreviation = "RMA"),
                  ),
                  EspnTeamScheduleCompetitorDto(
                    homeAway = "away",
                    winner = false,
                    score = EspnScheduleScoreDto(1),
                    team = EspnTeamDto(id = "83", displayName = "Barcelona", abbreviation = "BAR"),
                  ),
                ),
              ),
            ),
          ),
          EspnTeamScheduleEventDto(
            id = "ts_2",
            date = "2026-11-25T18:00Z",
            league = EspnLeagueDto(id = "15", name = "LaLiga", slug = "esp.1"),
            competitions = listOf(
              EspnTeamScheduleCompetitionDto(
                id = "ts_2",
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "post", completed = true)),
                competitors = listOf(
                  EspnTeamScheduleCompetitorDto(
                    homeAway = "home",
                    winner = false,
                    score = EspnScheduleScoreDto(1),
                    team = EspnTeamDto(id = "86", displayName = "Real Madrid", abbreviation = "RMA"),
                  ),
                  EspnTeamScheduleCompetitorDto(
                    homeAway = "away",
                    winner = false,
                    score = EspnScheduleScoreDto(1),
                    team = EspnTeamDto(id = "1068", displayName = "Atletico Madrid", abbreviation = "ATM"),
                  ),
                ),
              ),
            ),
          ),
        ),
      )
    }

    override suspend fun getLeagueStandings(league: String): EspnStandingsResponse {
      standingsRequestedCount++
      if (shouldFailStandings) throw IOException("Standings offline")
      return EspnStandingsResponse(
        name = "LaLiga",
        children = listOf(
          EspnStandingsChildDto(
            name = "Standings",
            standings = EspnStandingsTableDto(
              entries = listOf(
                EspnStandingsEntryDto(
                  team = EspnTeamDto(id = "86", displayName = "Real Madrid", abbreviation = "RMA"),
                  stats = listOf(
                    EspnStandingsStatDto(name = "rank", value = 1.0),
                    EspnStandingsStatDto(name = "gamesPlayed", value = 15.0),
                    EspnStandingsStatDto(name = "wins", value = 12.0),
                    EspnStandingsStatDto(name = "ties", value = 2.0),
                    EspnStandingsStatDto(name = "losses", value = 1.0),
                    EspnStandingsStatDto(name = "pointDifferential", value = 24.0),
                    EspnStandingsStatDto(name = "points", value = 38.0),
                  ),
                ),
              ),
            ),
          ),
        ),
      )
    }
  }

  @Test
  fun `MatchDetailViewModel preserves loaded data and increments refreshErrorCount on manual refresh failure`() = runTest {
    val api = ConfigurableFakeApi()
    val repo = FootballRepository(api = api, scores365Api = null)
    val store = ViewModelStore()
    val vm = MatchDetailViewModel(repository = repo, leagueSlug = "esp.1", eventId = "ev_1")
    store.put("detail_vm", vm)

    try {
      val initial = vm.uiState.first { it is MatchDetailUiState.Success } as MatchDetailUiState.Success
      assertEquals(1, initial.data.match.homeTeam.score)
      assertFalse(initial.isRefreshing)
      assertEquals(0, initial.refreshErrorCount)

      // Manual refresh failure keeps old score and increments refreshErrorCount
      api.shouldFailSummary = true
      vm.refresh()

      val afterFail = vm.uiState.first {
        it is MatchDetailUiState.Success && !it.isRefreshing && it.refreshErrorCount == 1
      } as MatchDetailUiState.Success
      assertEquals(1, afterFail.data.match.homeTeam.score)
      assertFalse(afterFail.isRefreshing)
      assertEquals(1, afterFail.refreshErrorCount)

      // Subsequent successful refresh updates score
      api.shouldFailSummary = false
      api.summaryHomeScore = "3"
      vm.refresh()
      val afterRecover = vm.uiState.first {
        it is MatchDetailUiState.Success && !it.isRefreshing && it.data.match.homeTeam.score == 3
      } as MatchDetailUiState.Success
      assertEquals(3, afterRecover.data.match.homeTeam.score)
      assertFalse(afterRecover.isRefreshing)
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchDetailViewModel loads league standings lazily and retries on failure`() = runTest {
    val api = ConfigurableFakeApi().apply { shouldFailStandings = true }
    val repo = FootballRepository(api = api, scores365Api = null)
    val store = ViewModelStore()
    val vm = MatchDetailViewModel(repository = repo, leagueSlug = "esp.1", eventId = "ev_1")
    store.put("detail_standings_vm", vm)

    try {
      vm.uiState.first { it is MatchDetailUiState.Success }
      assertEquals(0, api.standingsRequestedCount)

      vm.loadStandingsIfNeeded()
      val errState = vm.standingsState.first { it is LeagueStandingsUiState.Error }
      assertTrue(errState is LeagueStandingsUiState.Error)
      assertEquals(1, api.standingsRequestedCount)

      api.shouldFailStandings = false
      vm.retryStandings()
      val successState = vm.standingsState.first { it is LeagueStandingsUiState.Success }
        as LeagueStandingsUiState.Success
      assertEquals("ريال مدريد", successState.data.groups.first().entries.first().teamArabicName)
      assertEquals(2, api.standingsRequestedCount)
    } finally {
      store.clear()
    }
  }

  @Test
  fun `LeagueMatchesViewModel loads standings lazily on tab switch and retries cleanly`() = runTest {
    val api = ConfigurableFakeApi().apply { shouldFailStandings = true }
    val repo = FootballRepository(api = api, scores365Api = null)
    val store = ViewModelStore()
    val vm = LeagueMatchesViewModel(
      repository = repo,
      leagueSlug = "esp.1",
      leagueName = "الدوري الإسباني",
      leagueLogoUrl = null,
    )
    store.put("league_vm", vm)

    try {
      val loadedState = vm.screenState.first { it.uiState is LeagueMatchesUiState.Success }
      assertEquals(0, api.standingsRequestedCount)
      assertTrue(loadedState.uiState is LeagueMatchesUiState.Success)

      vm.selectSection(LeagueSection.STANDINGS)
      val standingsErrState = vm.screenState.first { it.standingsUiState is LeagueStandingsUiState.Error }
      assertEquals(1, api.standingsRequestedCount)
      assertTrue(standingsErrState.standingsUiState is LeagueStandingsUiState.Error)

      api.shouldFailStandings = false
      vm.retryStandings()
      val standingsReady = vm.screenState.first { it.standingsUiState is LeagueStandingsUiState.Success }
      val standingsSuccess = standingsReady.standingsUiState as LeagueStandingsUiState.Success
      assertEquals(1, standingsSuccess.data.groups.first().entries.size)
      assertEquals("ريال مدريد", standingsSuccess.data.groups.first().entries.first().teamArabicName)
    } finally {
      store.clear()
    }
  }

  @Test
  fun `TeamMatchesViewModel computes summary and applies status and search filters`() = runTest {
    val api = ConfigurableFakeApi()
    val repo = FootballRepository(api = api, scores365Api = null)
    val store = ViewModelStore()
    val vm = TeamMatchesViewModel(
      repository = repo,
      teamId = "86",
      teamArabicName = "ريال مدريد",
      teamLogoUrl = null,
      hintLeagueSlug = "esp.1",
    )
    store.put("team_vm", vm)

    try {
      val loaded = vm.screenState.first { it.uiState is TeamMatchesUiState.Success }
      val success = loaded.uiState as TeamMatchesUiState.Success
      assertEquals(2, success.totalMatchesCount)
      assertEquals(2, success.seasonSummary.played)
      assertEquals(1, success.seasonSummary.wins)
      assertEquals(1, success.seasonSummary.draws)
      assertEquals(0, success.seasonSummary.losses)
      assertEquals(4, success.seasonSummary.goalsFor)
      assertEquals(2, success.seasonSummary.goalsAgainst)

      vm.updateSearchQuery("برشلونة")
      val searchedState = vm.screenState.first {
        val ui = it.uiState as? TeamMatchesUiState.Success
        ui != null && ui.dayGroups.sumOf { g -> g.matches.size } == 1
      }
      val searched = searchedState.uiState as TeamMatchesUiState.Success
      assertEquals(1, searched.dayGroups.sumOf { it.matches.size })

      vm.selectFilter(MatchFilter.LIVE)
      val liveState = vm.screenState.first {
        val ui = it.uiState as? TeamMatchesUiState.Success
        it.selectedFilter == MatchFilter.LIVE && ui != null && ui.dayGroups.isEmpty()
      }
      val liveFiltered = liveState.uiState as TeamMatchesUiState.Success
      assertEquals(0, liveFiltered.dayGroups.size)

      // Manual refresh failure preserves previously loaded team schedule
      api.shouldFailSchedule = true
      vm.selectFilter(MatchFilter.ALL)
      vm.updateSearchQuery("")
      vm.refresh()
      val afterRefreshFail = vm.screenState.first {
        !it.isRefreshing && it.uiState is TeamMatchesUiState.Success &&
          it.uiState.totalMatchesCount == 2
      }
      assertTrue(afterRefreshFail.uiState is TeamMatchesUiState.Success)
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchesViewModel shows all live carryover matches including hidden leagues and honors custom league order`() = runTest {
    val today = MatchDay.today()
    val yesterdayParam = today.plusDays(-1).toApiDateParam()
    val todayParam = today.toApiDateParam()

    val multiLeagueApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        if (league != "all") return EspnScoreboardResponse()
        return when (dates) {
          yesterdayParam -> EspnScoreboardResponse(
            events = listOf(
              EspnEventDto(
                id = "carryover_rm_live",
                date = "2026-12-06T20:00Z",
                season = com.example.data.remote.EspnSeasonDto(slug = "2026-27-spanish-laliga"),
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "carryover_rm_live",
                    status = EspnStatusDto(
                      displayClock = "84'",
                      type = EspnStatusTypeDto(state = "in", completed = false),
                    ),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", score = "2", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                      EspnCompetitorDto(homeAway = "away", score = "1", team = EspnTeamDto(id = "83", displayName = "Barcelona")),
                    ),
                  ),
                ),
              ),
            ),
          )
          todayParam -> EspnScoreboardResponse(
            events = listOf(
              EspnEventDto(
                id = "eng_upcoming",
                date = "2026-12-07T19:00Z",
                season = com.example.data.remote.EspnSeasonDto(slug = "2026-27-english-premier-league"),
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "eng_upcoming",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "359", displayName = "Arsenal")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "363", displayName = "Chelsea")),
                    ),
                  ),
                ),
              ),
              EspnEventDto(
                id = "ksa_live_hidden",
                date = "2026-12-07T16:30Z",
                season = com.example.data.remote.EspnSeasonDto(slug = "2026-27-saudi-pro-league"),
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "ksa_live_hidden",
                    status = EspnStatusDto(
                      displayClock = "52'",
                      type = EspnStatusTypeDto(state = "in", completed = false),
                    ),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", score = "1", team = EspnTeamDto(id = "901", displayName = "Al Hilal")),
                      EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "902", displayName = "Al Nassr")),
                    ),
                  ),
                ),
              ),
            ),
          )
          else -> EspnScoreboardResponse()
        }
      }

      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ) = EspnScoreboardResponse()

      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    val tempPrefsFile = File.createTempFile("malaeb_vm_test_", ".preferences_pb").apply {
      deleteOnExit()
    }
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { tempPrefsFile },
    )
    val prefsRepo = UserPreferencesRepository(dataStore)
    val repo = FootballRepository(api = multiLeagueApi, scores365Api = null)
    val store = ViewModelStore()
    val vm = MatchesViewModel(repository = repo, preferencesRepository = prefsRepo)
    store.put("matches_vm", vm)

    try {
      // Wait for initial schedule + carryover live load
      val loaded = vm.screenState.first {
        val ui = it.uiState as? MatchesUiState.Success
        ui != null &&
          ui.leagueGroups.any { g -> g.leagueSlug == "esp.1" } &&
          ui.leagueGroups.any { g -> g.leagueSlug == "ksa.1" } &&
          ui.leagueGroups.any { g -> g.leagueSlug == "eng.1" }
      }
      val todayMatches = (loaded.uiState as MatchesUiState.Success).leagueGroups.flatMap { it.matches }
      assertTrue(todayMatches.any { it.id == "carryover_rm_live" && it.status == MatchStatus.LIVE })

      // Hide Saudi League: hidden from home feed, but MUST STILL appear in Live screen without exception
      vm.setLeagueVisible("ksa.1", false)
      val afterHide = vm.screenState.first {
        val ui = it.uiState as? MatchesUiState.Success
        ui != null && ui.leagueGroups.none { g -> g.leagueSlug == "ksa.1" }
      }
      assertEquals(2, afterHide.liveTodayCount)
      assertTrue(afterHide.liveTodayGroups.any { it.leagueSlug == "ksa.1" })
      assertTrue(afterHide.liveTodayGroups.any { it.leagueSlug == "esp.1" })

      // Default order puts major tournaments (priority ascending: esp.1=3, ksa.1=4) regardless of live/today status;
      // Check re-showing Saudi League and reordering so ksa.1 is #1 and eng.1 is #2 ahead of esp.1
      vm.setLeagueVisible("ksa.1", true)
      vm.saveLeagueOrder(listOf("ksa.1", "eng.1", "esp.1"))
      val reordered = vm.screenState.first {
        val ui = it.uiState as? MatchesUiState.Success
        it.hasCustomLeagueOrder &&
          ui != null &&
          ui.leagueGroups.take(3).map { g -> g.leagueSlug } == listOf("ksa.1", "eng.1", "esp.1")
      }
      assertEquals(
        listOf("ksa.1", "eng.1", "esp.1"),
        (reordered.uiState as MatchesUiState.Success).leagueGroups.take(3).map { it.leagueSlug },
      )
      assertEquals(
        listOf("ksa.1", "eng.1", "esp.1"),
        reordered.availableLeagues.take(3).map { it.slug },
      )
      // Live feed groups ALSO honor the exact same league display order
      assertEquals(
        listOf("ksa.1", "esp.1"),
        reordered.liveTodayGroups.map { it.leagueSlug },
      )

      // Reset custom order restores default major-tournament priority order (eng.1=2, esp.1=3, ksa.1=4)
      vm.resetLeagueOrder()
      val afterReset = vm.screenState.first { state ->
        val ui = state.uiState as? MatchesUiState.Success ?: return@first false
        !state.hasCustomLeagueOrder &&
          ui.leagueGroups.take(3).map { g -> g.leagueSlug } == listOf("eng.1", "esp.1", "ksa.1")
      }
      assertFalse(afterReset.hasCustomLeagueOrder)
      assertEquals(
        listOf("eng.1", "esp.1", "ksa.1"),
        (afterReset.uiState as MatchesUiState.Success).leagueGroups.take(3).map { it.leagueSlug },
      )
      assertEquals("fifa.world", afterReset.availableLeagues.first().slug)
    } finally {
      store.clear()
      tempPrefsFile.delete()
    }
  }

  @Test
  fun `MatchesViewModel syncs alias slugs today counts clean favorite team names and League-Team ViewModels`() = runTest {
    val today = MatchDay.today()
    val yesterday = today.plusDays(-1)
    val todayApiParam = today.toApiDateParam()
    val yesterdayApiParam = yesterday.toApiDateParam()

    val syncApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        if (league != "all") return EspnScoreboardResponse()
        return when (dates) {
          todayApiParam -> EspnScoreboardResponse(
            events = listOf(
              EspnEventDto(
                id = "today_ksa",
                uid = "s:600~l:2488~e:today_ksa",
                date = "2026-12-06T18:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "today_ksa",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(
                        homeAway = "home",
                        team = EspnTeamDto(id = "701", displayName = "Al-Hilal (KSA)"),
                      ),
                      EspnCompetitorDto(
                        homeAway = "away",
                        team = EspnTeamDto(id = "702", displayName = "Al-Nassr FC"),
                      ),
                    ),
                  ),
                ),
              ),
            ),
          )
          yesterdayApiParam -> EspnScoreboardResponse(
            events = listOf(
              EspnEventDto(
                id = "yest_esp",
                uid = "s:600~l:15~e:yest_esp",
                date = "2026-12-05T19:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "yest_esp",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "post", completed = true)),
                    competitors = listOf(
                      EspnCompetitorDto(
                        homeAway = "home",
                        score = "2",
                        team = EspnTeamDto(id = "86", displayName = "Real Madrid CF"),
                      ),
                      EspnCompetitorDto(
                        homeAway = "away",
                        score = "1",
                        team = EspnTeamDto(id = "703", displayName = "Bayer 04 Leverkusen"),
                      ),
                    ),
                  ),
                ),
              ),
            ),
          )
          else -> EspnScoreboardResponse()
        }
      }

      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ) = EspnScoreboardResponse()

      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    val tempPrefsFile = File.createTempFile("malaeb_sync_test_", ".preferences_pb").apply {
      deleteOnExit()
    }
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { tempPrefsFile },
    )
    val prefsRepo = UserPreferencesRepository(dataStore)
    prefsRepo.toggleFavoriteTeam(teamId = "703", arabicName = "Bayer 04 Leverkusen (GER)", logoUrl = null)

    val repo = FootballRepository(api = syncApi, scores365Api = null)
    val store = ViewModelStore()
    val vm = MatchesViewModel(repository = repo, preferencesRepository = prefsRepo)
    store.put("sync_matches_vm", vm)

    try {
      val todayState = vm.screenState.first {
        val ui = it.uiState as? MatchesUiState.Success
        ui != null && ui.leagueGroups.any { g -> g.leagueSlug == "ksa.1" }
      }
      val ksaToday = todayState.availableLeagues.first { it.slug == "ksa.1" }
      assertEquals(1, ksaToday.matchCountToday)
      assertEquals("باير ليفركوزن", todayState.favoriteTeams.first { it.id == "703" }.arabicName)

      // Major tournaments remain at top by default even when ksa.1 is the only league with a match today
      assertEquals(
        listOf("fifa.world", "uefa.champions", "eng.1", "esp.1", "ksa.1"),
        todayState.availableLeagues.take(5).map { it.slug },
      )

      // Switching Home date to yesterday MUST NOT zero out Today's count in availableLeagues!
      vm.selectDate(yesterday)
      val yestState = vm.screenState.first {
        val ui = it.uiState as? MatchesUiState.Success
        it.selectedDate == yesterday && ui != null && ui.leagueGroups.any { g -> g.leagueSlug == "esp.1" }
      }
      val ksaWhileViewingYesterday = yestState.availableLeagues.first { it.slug == "ksa.1" }
      assertEquals(1, ksaWhileViewingYesterday.matchCountToday)

      // Hide using alias slug "sau.1" must still hide canonical "ksa.1"
      vm.setLeagueVisible("sau.1", false)
      val afterAliasHide = vm.screenState.first { state ->
        state.availableLeagues.firstOrNull { it.slug == "ksa.1" }?.isVisible == false
      }
      assertFalse(afterAliasHide.availableLeagues.first { it.slug == "ksa.1" }.isVisible)
    } finally {
      store.clear()
      tempPrefsFile.delete()
    }

    // Verify LeagueMatchesViewModel and TeamMatchesViewModel canonicalize route alias slugs & noisy names
    val leagueStore = ViewModelStore()
    val leagueVm = LeagueMatchesViewModel(
      repository = repo,
      leagueSlug = "sau.1",
      leagueName = "Roshn Saudi League 2025-26",
      leagueLogoUrl = null,
    )
    leagueStore.put("alias_league_vm", leagueVm)

    val teamStore = ViewModelStore()
    val teamVm = TeamMatchesViewModel(
      repository = repo,
      teamId = "127",
      teamArabicName = "FC Schalke 04 (GER)",
      teamLogoUrl = null,
      hintLeagueSlug = "esp.copa-del-rey",
    )
    teamStore.put("noisy_team_vm", teamVm)

    try {
      assertEquals("ksa.1", leagueVm.screenState.value.leagueSlug)
      assertEquals("دوري روشن السعودي", leagueVm.screenState.value.leagueName)
      assertEquals("شالكه", teamVm.screenState.value.teamArabicName)
    } finally {
      leagueStore.clear()
      teamStore.clear()
    }
  }

  @Test
  fun `MatchesViewModel keeps Champions League and other leagues separated and loads UCL in LeagueMatchesViewModel`() = runTest {
    val today = MatchDay.today()
    val todayApi = today.toApiDateParam()
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        return when (league) {
          "all" -> EspnScoreboardResponse(
            leagues = listOf(EspnLeagueDto(id = "46", name = "Soccer", slug = "all")),
            events = listOf(
              EspnEventDto(
                id = "ucl_today",
                uid = "s:600~l:46~e:ucl_today",
                date = "2026-12-08T20:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "ucl_today",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "364", displayName = "Liverpool")),
                    ),
                  ),
                ),
              ),
              EspnEventDto(
                id = "other_cup_a",
                uid = "s:600~l:88801~e:other_cup_a",
                date = "2026-12-08T18:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "other_cup_a",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "701", displayName = "Club A")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "702", displayName = "Club B")),
                    ),
                  ),
                ),
              ),
              EspnEventDto(
                id = "other_cup_b",
                uid = "s:600~l:88802~e:other_cup_b",
                date = "2026-12-08T19:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "other_cup_b",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "703", displayName = "Club C")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "704", displayName = "Club D")),
                    ),
                  ),
                ),
              ),
            ),
          )
          "uefa.champions" -> if (dates == todayApi) {
            EspnScoreboardResponse(
              leagues = listOf(EspnLeagueDto(id = "2", name = "UEFA Champions League", slug = "uefa.champions")),
              events = listOf(
                EspnEventDto(
                  id = "ucl_today",
                  uid = "s:600~l:2~e:ucl_today",
                  date = "2026-12-08T20:00Z",
                  competitions = listOf(
                    EspnCompetitionDto(
                      id = "ucl_today",
                      status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                      competitors = listOf(
                        EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                        EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "364", displayName = "Liverpool")),
                      ),
                    ),
                  ),
                ),
              ),
            )
          } else {
            EspnScoreboardResponse()
          }
          else -> EspnScoreboardResponse()
        }
      }

      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ): EspnScoreboardResponse {
        if (league != "uefa.champions") return EspnScoreboardResponse()
        val leagueDto = EspnLeagueDto(
          id = "2",
          name = "UEFA Champions League",
          slug = "uefa.champions",
          calendar = listOf("2026-12-08T20:00Z"),
        )
        return when (dates) {
          null -> EspnScoreboardResponse(leagues = listOf(leagueDto), events = emptyList())
          "20261201-20261231" -> EspnScoreboardResponse(
            leagues = listOf(leagueDto),
            events = listOf(
              EspnEventDto(
                id = "ucl_season_1",
                date = "2026-12-08T20:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "ucl_season_1",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "364", displayName = "Liverpool")),
                    ),
                  ),
                ),
              ),
            ),
          )
          else -> EspnScoreboardResponse(leagues = listOf(leagueDto), events = emptyList())
        }
      }

      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    val tempFile = java.io.File.createTempFile("malaeb_sep_prefs", ".preferences_pb")
    val dataStore = PreferenceDataStoreFactory.create(produceFile = { tempFile })
    val prefs = UserPreferencesRepository(dataStore)
    val repo = FootballRepository(api = api, scores365Api = null)
    val store = ViewModelStore()
    val vm = MatchesViewModel(repo, prefs)
    store.put("sep_vm", vm)
    try {
      val state = vm.screenState.first {
        val ui = it.uiState as? MatchesUiState.Success
        ui != null && ui.leagueGroups.size == 3
      }
      val ui = state.uiState as MatchesUiState.Success
      assertEquals(setOf("uefa.champions", "espn.88801", "espn.88802"), ui.leagueGroups.map { it.leagueSlug }.toSet())
      val uclGroup = ui.leagueGroups.first { it.leagueSlug == "uefa.champions" }
      assertEquals("دوري أبطال أوروبا", uclGroup.leagueArabicName)
      assertEquals(1, state.availableLeagues.first { it.slug == "uefa.champions" }.matchCountToday)
    } finally {
      store.clear()
      tempFile.delete()
    }

    val leagueStore = ViewModelStore()
    val uclVm = LeagueMatchesViewModel(
      repository = repo,
      leagueSlug = "uefa.champions",
      leagueName = "دوري أبطال أوروبا",
      leagueLogoUrl = null,
    )
    leagueStore.put("ucl_vm", uclVm)
    try {
      val leagueState = uclVm.screenState.first { it.uiState is LeagueMatchesUiState.Success }
      val leagueUi = leagueState.uiState as LeagueMatchesUiState.Success
      assertEquals(1, leagueUi.counts.all)
      assertEquals(listOf("ucl_season_1"), leagueUi.dayGroups.flatMap { it.matches }.map { it.id })
    } finally {
      leagueStore.clear()
    }
  }

  @Test
  fun `SplashTransitionPolicy holds minimum beat, waits while loading, and enforces timeout cap`() {
    assertFalse(
      com.example.ui.screens.SplashTransitionPolicy.shouldDismissSplash(
        elapsedMs = 0L,
        isInitialLoadSettled = true,
      ),
    )
    assertFalse(
      com.example.ui.screens.SplashTransitionPolicy.shouldDismissSplash(
        elapsedMs = com.example.ui.screens.SplashTransitionPolicy.MIN_SPLASH_DURATION_MS - 1L,
        isInitialLoadSettled = true,
      ),
    )
    assertTrue(
      com.example.ui.screens.SplashTransitionPolicy.shouldDismissSplash(
        elapsedMs = com.example.ui.screens.SplashTransitionPolicy.MIN_SPLASH_DURATION_MS,
        isInitialLoadSettled = true,
      ),
    )
    assertFalse(
      com.example.ui.screens.SplashTransitionPolicy.shouldDismissSplash(
        elapsedMs = com.example.ui.screens.SplashTransitionPolicy.MIN_SPLASH_DURATION_MS + 400L,
        isInitialLoadSettled = false,
      ),
    )
    assertTrue(
      com.example.ui.screens.SplashTransitionPolicy.shouldDismissSplash(
        elapsedMs = com.example.ui.screens.SplashTransitionPolicy.MAX_SPLASH_TIMEOUT_MS,
        isInitialLoadSettled = false,
      ),
    )
  }

  @Test
  fun `MatchesViewModel enforces online-only launch gate, unlocks and warms session cache on reconnect, and clears on close`() = runTest {
    val prefsFile = File.createTempFile("malaeb_online_gate_prefs_", ".preferences_pb").apply {
      deleteOnExit()
    }
    try {
      val today = MatchDay.today()
      val todayParam = today.toApiDateParam()
      val tomorrowParam = today.plusDays(1).toApiDateParam()
      val onlineFlow = MutableStateFlow(false)

      val fakeConnectivity = object : ConnectivityObserver {
        override fun isOnline(): Boolean = onlineFlow.value
        override fun observeIsOnline(): Flow<Boolean> = onlineFlow
      }

      var scoreboardRequests = 0
      val api = object : EspnSoccerApi {
        override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
          scoreboardRequests++
          if (!onlineFlow.value) throw IOException("Offline")
          if (league != "all") return EspnScoreboardResponse()
          val id = when (dates) {
            todayParam -> "online_today_match"
            tomorrowParam -> "warmed_tomorrow_match"
            else -> return EspnScoreboardResponse()
          }
          return EspnScoreboardResponse(
            leagues = listOf(EspnLeagueDto(id = "740", name = "LaLiga", slug = "esp.1")),
            events = listOf(
              EspnEventDto(
                id = id,
                date = "2026-12-08T19:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = id,
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "83", displayName = "Barcelona")),
                    ),
                  ),
                ),
              ),
            ),
          )
        }

        override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
        override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
        override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
        override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
      }

      val dataStore = PreferenceDataStoreFactory.create(
        scope = backgroundScope,
        produceFile = { prefsFile },
      )
      val prefs = UserPreferencesRepository(dataStore)
      val repo = FootballRepository(
        api = api,
        scores365Api = null,
        enableLaunchCacheWarming = true,
      )
      val vmStore = ViewModelStore()
      val vm = MatchesViewModel(
        repository = repo,
        preferencesRepository = prefs,
        connectivityObserver = fakeConnectivity,
      )
      vmStore.put("online_gate_vm", vm)
      try {
        // Offline at launch: gate is active and zero API requests are issued
        val gatedState = vm.screenState.first { it.requiresOnlineConnection }
        assertTrue(gatedState.requiresOnlineConnection)
        assertEquals(0, scoreboardRequests)

        // Manual retry while still offline keeps the app gated
        vm.retryOnlineConnection()
        val stillGated = vm.screenState.first { !it.isCheckingConnection }
        assertTrue(stillGated.requiresOnlineConnection)
        assertEquals(0, scoreboardRequests)

        // Connection comes back online: gate unlocks automatically and loads today's matches
        onlineFlow.value = true
        val unlockedState = vm.screenState.first {
          !it.requiresOnlineConnection && it.uiState is MatchesUiState.Success
        }
        assertFalse(unlockedState.requiresOnlineConnection)
        val ui = unlockedState.uiState as MatchesUiState.Success
        assertEquals("online_today_match", ui.leagueGroups.flatMap { it.matches }.single().id)
        assertEquals("online_today_match", repo.getCachedMatchesForDate(today)?.single()?.id)

        // Launch warm-up runs asynchronously in IO; wait on IO wall clock for warmed tomorrow cache
        val warmedTomorrow = kotlinx.coroutines.withContext(Dispatchers.IO) {
          var cached = repo.getCachedMatchesForDate(today.plusDays(1))
          var attempts = 0
          while (cached == null && attempts < 60) {
            kotlinx.coroutines.delay(50L)
            cached = repo.getCachedMatchesForDate(today.plusDays(1))
            attempts++
          }
          cached
        }
        assertEquals("warmed_tomorrow_match", warmedTomorrow?.single()?.id)

        // Closing the app clears all cached session data
        repo.clearSessionCache()
        assertEquals(null, repo.getCachedMatchesForDate(today))
        assertEquals(null, repo.getCachedMatchesForDate(today.plusDays(1)))
      } finally {
        vmStore.clear()
      }
    } finally {
      prefsFile.delete()
    }
  }

  @Test
  fun `LeaguesScreen moveItem and computeDragSwapDirection support smooth inline drag reordering`() {
    val initial = listOf("eng.1", "esp.1", "ksa.1", "uefa.champions")

    assertEquals(
      listOf("ksa.1", "eng.1", "esp.1", "uefa.champions"),
      com.example.ui.screens.moveItem(initial, fromIndex = 2, toIndex = 0),
    )
    assertEquals(
      listOf("esp.1", "ksa.1", "eng.1", "uefa.champions"),
      com.example.ui.screens.moveItem(initial, fromIndex = 0, toIndex = 2),
    )
    assertEquals(initial, com.example.ui.screens.moveItem(initial, fromIndex = 1, toIndex = 1))
    assertEquals(initial, com.example.ui.screens.moveItem(initial, fromIndex = -1, toIndex = 2))
    assertEquals(initial, com.example.ui.screens.moveItem(initial, fromIndex = 1, toIndex = 9))

    assertEquals(
      -1,
      com.example.ui.screens.computeDragSwapDirection(
        draggedCenterY = 95f,
        prevCenterY = 100f,
        nextCenterY = 200f,
      ),
    )
    assertEquals(
      1,
      com.example.ui.screens.computeDragSwapDirection(
        draggedCenterY = 205f,
        prevCenterY = 100f,
        nextCenterY = 200f,
      ),
    )
    assertEquals(
      0,
      com.example.ui.screens.computeDragSwapDirection(
        draggedCenterY = 150f,
        prevCenterY = 100f,
        nextCenterY = 200f,
      ),
    )
  }

  @Test
  fun `MatchesViewModel selectDate cancels stale slow date request so older day never overwrites newer selection`() = runTest {
    val prefsFile = File.createTempFile("malaeb_cancel_date_prefs_", ".preferences_pb").apply {
      deleteOnExit()
    }
    try {
      val today = MatchDay.today()
      val tomorrow = today.plusDays(1)
      val yesterday = today.plusDays(-1)
      val todayParam = today.toApiDateParam()
      val tomorrowParam = tomorrow.toApiDateParam()
      val yesterdayParam = yesterday.toApiDateParam()

      val tomorrowStarted = CompletableDeferred<Unit>()
      val tomorrowRelease = CompletableDeferred<Unit>()

      fun singleMatchResponse(matchId: String): EspnScoreboardResponse = EspnScoreboardResponse(
        leagues = listOf(EspnLeagueDto(id = "740", name = "LaLiga", slug = "esp.1")),
        events = listOf(
          EspnEventDto(
            id = matchId,
            date = "2026-12-08T19:00Z",
            competitions = listOf(
              EspnCompetitionDto(
                id = matchId,
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                  EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "83", displayName = "Barcelona")),
                ),
              ),
            ),
          ),
        ),
      )

      val api = object : EspnSoccerApi {
        override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
          if (league != "all") return EspnScoreboardResponse()
          return when (dates) {
            todayParam -> singleMatchResponse("today_match")
            tomorrowParam -> {
              tomorrowStarted.complete(Unit)
              tomorrowRelease.await()
              singleMatchResponse("stale_tomorrow_match")
            }
            yesterdayParam -> singleMatchResponse("fresh_yesterday_match")
            else -> EspnScoreboardResponse()
          }
        }

        override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
        override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
        override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
        override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
      }

      val dataStore = PreferenceDataStoreFactory.create(
        scope = backgroundScope,
        produceFile = { prefsFile },
      )
      val prefs = UserPreferencesRepository(dataStore)
      val repo = FootballRepository(api = api, scores365Api = null)
      val vmStore = ViewModelStore()
      val vm = MatchesViewModel(repo, prefs)
      vmStore.put("cancel_date_vm", vm)
      try {
        vm.screenState.first { it.uiState is MatchesUiState.Success }

        vm.selectDate(tomorrow)
        tomorrowStarted.await()

        vm.selectDate(yesterday)
        val yesterdayState = vm.screenState.first { state ->
          state.selectedDate == yesterday && state.uiState is MatchesUiState.Success
        }
        tomorrowRelease.complete(Unit)

        val finalState = vm.screenState.first { !it.isRefreshing && it.uiState is MatchesUiState.Success }
        assertEquals(yesterday, finalState.selectedDate)
        val renderedIds = (yesterdayState.uiState as MatchesUiState.Success)
          .leagueGroups.flatMap { it.matches }.map { it.id }
        assertEquals(listOf("fresh_yesterday_match"), renderedIds)
      } finally {
        vmStore.clear()
      }
    } finally {
      prefsFile.delete()
    }
  }

  @Test
  fun `LeagueMatchesViewModel refresh keeps isRefreshing true until both season and standings finish`() = runTest {
    var gateEnabled = false
    val seasonGate = CompletableDeferred<Unit>()
    val standingsGate = CompletableDeferred<Unit>()

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()

      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ): EspnScoreboardResponse {
        if (gateEnabled && dates == null) {
          seasonGate.await()
        }
        val leagueDto = EspnLeagueDto(id = "700", name = "Premier League", slug = "eng.1")
        return EspnScoreboardResponse(
          leagues = listOf(leagueDto),
          events = listOf(
            EspnEventDto(
              id = "epl_1",
              date = "2026-12-08T18:00Z",
              competitions = listOf(
                EspnCompetitionDto(
                  id = "epl_1",
                  status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                  competitors = listOf(
                    EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "359", displayName = "Arsenal")),
                    EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "363", displayName = "Chelsea")),
                  ),
                ),
              ),
            ),
          ),
        )
      }

      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse {
        if (gateEnabled) {
          standingsGate.await()
        }
        return EspnStandingsResponse(
          name = "Premier League",
          children = listOf(
            EspnStandingsChildDto(
              name = "Standings",
              standings = EspnStandingsTableDto(
                entries = listOf(
                  EspnStandingsEntryDto(
                    team = EspnTeamDto(id = "359", displayName = "Arsenal"),
                    stats = listOf(
                      EspnStandingsStatDto(name = "rank", value = 1.0),
                      EspnStandingsStatDto(name = "points", value = 30.0),
                    ),
                  ),
                ),
              ),
            ),
          ),
        )
      }
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val vmStore = ViewModelStore()
    val vm = LeagueMatchesViewModel(
      repository = repo,
      leagueSlug = "eng.1",
      leagueName = "الدوري الإنجليزي",
      leagueLogoUrl = null,
    )
    vmStore.put("league_refresh_vm", vm)
    try {
      vm.screenState.first { it.uiState is LeagueMatchesUiState.Success }
      vm.selectSection(LeagueSection.STANDINGS)
      vm.screenState.first { it.standingsUiState is LeagueStandingsUiState.Success }
      vm.selectSection(LeagueSection.MATCHES)

      gateEnabled = true
      vm.refresh()

      val refreshingBoth = vm.screenState.first { it.isRefreshing }
      assertTrue(refreshingBoth.isRefreshing)

      // Finish standings first — season is still running, so isRefreshing must stay true
      standingsGate.complete(Unit)
      val afterStandingsOnly = vm.screenState.value
      assertTrue(afterStandingsOnly.isRefreshing)

      // Now finish season — both done, so isRefreshing clears
      seasonGate.complete(Unit)
      val doneState = vm.screenState.first { !it.isRefreshing }
      assertFalse(doneState.isRefreshing)
    } finally {
      vmStore.clear()
    }
  }

  @Test
  fun `TeamMatchesViewModel refresh cancels superseded job and clears refreshing state`() = runTest {
    var callCount = 0
    val firstRefreshStarted = CompletableDeferred<Unit>()
    val firstRefreshGate = CompletableDeferred<Unit>()
    val secondRefreshGate = CompletableDeferred<Unit>()

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()

      override suspend fun getTeamSchedule(
        league: String,
        teamId: String,
        fixture: Boolean?,
      ): EspnTeamScheduleResponse {
        val currentCall = ++callCount
        if (currentCall in 3..4) {
          firstRefreshStarted.complete(Unit)
          firstRefreshGate.await()
        } else if (currentCall >= 5) {
          secondRefreshGate.await()
        }
        val matchId = if (currentCall >= 5) "latest_team_match" else "initial_team_match"
        return EspnTeamScheduleResponse(
          events = listOf(
            EspnTeamScheduleEventDto(
              id = matchId,
              date = "2026-12-08T19:00Z",
              competitions = listOf(
                EspnTeamScheduleCompetitionDto(
                  id = matchId,
                  status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                  competitors = listOf(
                    EspnTeamScheduleCompetitorDto(
                      homeAway = "home",
                      team = EspnTeamDto(id = "86", displayName = "Real Madrid"),
                    ),
                    EspnTeamScheduleCompetitorDto(
                      homeAway = "away",
                      team = EspnTeamDto(id = "83", displayName = "Barcelona"),
                    ),
                  ),
                ),
              ),
            ),
          ),
        )
      }
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val vmStore = ViewModelStore()
    val vm = TeamMatchesViewModel(
      repository = repo,
      teamId = "86",
      teamArabicName = "ريال مدريد",
      teamLogoUrl = null,
      hintLeagueSlug = "esp.1",
    )
    vmStore.put("team_refresh_vm", vm)
    try {
      vm.screenState.first { it.uiState is TeamMatchesUiState.Success }

      vm.refresh()
      firstRefreshStarted.await()
      val refreshingState = vm.screenState.first { it.isRefreshing }
      assertTrue(refreshingState.isRefreshing)

      // Supersede first refresh before it completes
      vm.refresh()
      firstRefreshGate.complete(Unit)
      secondRefreshGate.complete(Unit)

      val settled = vm.screenState.first { state ->
        !state.isRefreshing &&
          (state.uiState as? TeamMatchesUiState.Success)
            ?.dayGroups?.flatMap { it.matches }?.any { it.id == "latest_team_match" } == true
      }
      assertFalse(settled.isRefreshing)
    } finally {
      vmStore.clear()
    }
  }

  @Test
  fun `LeagueMatchesViewModel shows CANCELED, SUSPENDED, ABANDONED, and UNKNOWN only in ALL without duplicates`() = runTest {
    fun event(id: String, name: String, state: String, detail: String = "") = EspnEventDto(
      id = id,
      date = "2026-12-08T19:00Z",
      competitions = listOf(
        EspnCompetitionDto(
          id = id,
          status = EspnStatusDto(type = EspnStatusTypeDto(name = name, state = state, detail = detail)),
          competitors = listOf(
            EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "359", displayName = "Arsenal")),
            EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "363", displayName = "Chelsea")),
          ),
        ),
      ),
    )

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?): EspnScoreboardResponse {
        return EspnScoreboardResponse(
          leagues = listOf(EspnLeagueDto(id = "700", name = "Premier League", slug = "eng.1")),
          events = listOf(
            event("m_live", "STATUS_FIRST_HALF", "in"),
            event("m_up", "STATUS_SCHEDULED", "pre"),
            event("m_fin", "STATUS_FULL_TIME", "post"),
            event("m_can", "STATUS_CANCELED", "post"),
            event("m_sus", "STATUS_SUSPENDED", "in"),
            event("m_abn", "STATUS_ABANDONED", "post"),
            event("m_unk", "STATUS_MYSTERY", "", detail = "SEMI-FINAL"),
          ),
        )
      }
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val vmStore = ViewModelStore()
    val vm = LeagueMatchesViewModel(repo, "eng.1", "الدوري الإنجليزي", null)
    vmStore.put("league_non_std_vm", vm)
    try {
      val allState = vm.screenState.first { it.uiState is LeagueMatchesUiState.Success }.uiState as LeagueMatchesUiState.Success
      val allIds = allState.dayGroups.flatMap { it.matches }.map { it.id }
      assertEquals(7, allState.counts.all)
      assertEquals(1, allState.counts.live)
      assertEquals(1, allState.counts.upcoming)
      assertEquals(1, allState.counts.finished)
      assertEquals(allIds.size, allIds.toSet().size)
      assertEquals(setOf("m_live", "m_up", "m_fin", "m_can", "m_sus", "m_abn", "m_unk"), allIds.toSet())

      vm.selectFilter(MatchFilter.LIVE)
      val liveIds = (vm.screenState.first { it.selectedFilter == MatchFilter.LIVE }.uiState as LeagueMatchesUiState.Success)
        .dayGroups.flatMap { it.matches }.map { it.id }
      assertEquals(listOf("m_live"), liveIds)

      vm.selectFilter(MatchFilter.UPCOMING)
      val upIds = (vm.screenState.first { it.selectedFilter == MatchFilter.UPCOMING }.uiState as LeagueMatchesUiState.Success)
        .dayGroups.flatMap { it.matches }.map { it.id }
      assertEquals(listOf("m_up"), upIds)

      vm.selectFilter(MatchFilter.FINISHED)
      val finIds = (vm.screenState.first { it.selectedFilter == MatchFilter.FINISHED }.uiState as LeagueMatchesUiState.Success)
        .dayGroups.flatMap { it.matches }.map { it.id }
      assertEquals(listOf("m_fin"), finIds)
    } finally {
      vmStore.clear()
    }
  }

  @Test
  fun `TeamMatchesViewModel shows CANCELED, SUSPENDED, ABANDONED, and UNKNOWN only in ALL without duplicates`() = runTest {
    fun teamEvent(id: String, name: String, state: String, detail: String = "") = EspnTeamScheduleEventDto(
      id = id,
      date = "2026-12-08T19:00Z",
      competitions = listOf(
        EspnTeamScheduleCompetitionDto(
          id = id,
          status = EspnStatusDto(type = EspnStatusTypeDto(name = name, state = state, detail = detail)),
          competitors = listOf(
            EspnTeamScheduleCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
            EspnTeamScheduleCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "83", displayName = "Barcelona")),
          ),
        ),
      ),
    )

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?): EspnTeamScheduleResponse {
        return EspnTeamScheduleResponse(
          events = listOf(
            teamEvent("t_live", "STATUS_FIRST_HALF", "in"),
            teamEvent("t_up", "STATUS_SCHEDULED", "pre"),
            teamEvent("t_fin", "STATUS_FULL_TIME", "post"),
            teamEvent("t_can", "STATUS_CANCELED", "post"),
            teamEvent("t_sus", "STATUS_SUSPENDED", "in"),
            teamEvent("t_abn", "STATUS_ABANDONED", "post"),
            teamEvent("t_unk", "STATUS_MYSTERY", "", detail = "SEMI-FINAL"),
          ),
        )
      }
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val vmStore = ViewModelStore()
    val vm = TeamMatchesViewModel(repo, "86", "ريال مدريد", null, "esp.1")
    vmStore.put("team_non_std_vm", vm)
    try {
      val allState = vm.screenState.first { it.uiState is TeamMatchesUiState.Success }.uiState as TeamMatchesUiState.Success
      val allIds = allState.dayGroups.flatMap { it.matches }.map { it.id }
      assertEquals(7, allState.counts.all)
      assertEquals(1, allState.counts.live)
      assertEquals(1, allState.counts.upcoming)
      assertEquals(1, allState.counts.finished)
      assertEquals(allIds.size, allIds.toSet().size)
      assertEquals(setOf("t_live", "t_up", "t_fin", "t_can", "t_sus", "t_abn", "t_unk"), allIds.toSet())

      vm.selectFilter(MatchFilter.LIVE)
      val liveIds = (vm.screenState.first { it.selectedFilter == MatchFilter.LIVE }.uiState as TeamMatchesUiState.Success)
        .dayGroups.flatMap { it.matches }.map { it.id }
      assertEquals(listOf("t_live"), liveIds)

      vm.selectFilter(MatchFilter.UPCOMING)
      val upIds = (vm.screenState.first { it.selectedFilter == MatchFilter.UPCOMING }.uiState as TeamMatchesUiState.Success)
        .dayGroups.flatMap { it.matches }.map { it.id }
      assertEquals(listOf("t_up"), upIds)

      vm.selectFilter(MatchFilter.FINISHED)
      val finIds = (vm.screenState.first { it.selectedFilter == MatchFilter.FINISHED }.uiState as TeamMatchesUiState.Success)
        .dayGroups.flatMap { it.matches }.map { it.id }
      assertEquals(listOf("t_fin"), finIds)
    } finally {
      vmStore.clear()
    }
  }

  private fun createTestPreferencesRepo(scope: kotlinx.coroutines.CoroutineScope): UserPreferencesRepository {
    val tempPrefsFile = File.createTempFile("malaeb_p2_test_", ".preferences_pb").apply {
      deleteOnExit()
    }
    val dataStore = PreferenceDataStoreFactory.create(
      scope = scope,
      produceFile = { tempPrefsFile },
    )
    return UserPreferencesRepository(dataStore)
  }

  private fun scoreboardWithEvent(
    eventId: String,
    homeScore: String = "0",
    awayScore: String = "0",
    state: String = "in",
    statusName: String = "STATUS_FIRST_HALF",
    displayClock: String = "32'",
    clock: Double = 1920.0,
    date: String = "2026-12-21T17:00Z",
    leagueSlug: String = "eng.1",
  ): EspnScoreboardResponse = EspnScoreboardResponse(
    leagues = listOf(EspnLeagueDto(id = "23", name = "Premier League", slug = leagueSlug)),
    events = listOf(
      EspnEventDto(
        id = eventId,
        date = date,
        competitions = listOf(
          EspnCompetitionDto(
            id = eventId,
            date = date,
            status = EspnStatusDto(
              clock = clock,
              displayClock = displayClock,
              type = EspnStatusTypeDto(state = state, name = statusName, completed = state == "post"),
            ),
            competitors = listOf(
              EspnCompetitorDto(homeAway = "home", score = homeScore, team = EspnTeamDto(id = "359", displayName = "Arsenal")),
              EspnCompetitorDto(homeAway = "away", score = awayScore, team = EspnTeamDto(id = "363", displayName = "Chelsea")),
            ),
          ),
        ),
      ),
    ),
  )

  @Test
  fun `MatchesViewModel deduplicates today and live refresh into one request pair and skips redundant stale check`() = runTest {
    val today = MatchDay.today()
    val todayParam = today.toApiDateParam()
    val yesterdayParam = today.plusDays(-1).toApiDateParam()
    val todayCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val yesterdayCalls = java.util.concurrent.atomic.AtomicInteger(0)

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        when (dates) {
          todayParam -> todayCalls.incrementAndGet()
          yesterdayParam -> yesterdayCalls.incrementAndGet()
        }
        return if (dates == todayParam) {
          scoreboardWithEvent(eventId = "m_dedup_1", homeScore = "1", awayScore = "0")
        } else {
          EspnScoreboardResponse()
        }
      }
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    var nowMs = 10_000L
    val repo = FootballRepository(api = api, scores365Api = null, clock = { nowMs })
    val store = ViewModelStore()
    val vm = MatchesViewModel(repo, createTestPreferencesRepo(backgroundScope))
    store.put("p2_dedup_vm", vm)
    try {
      vm.screenState.first { it.uiState is MatchesUiState.Success && it.liveTodayUiState is MatchesUiState.Success }
      assertEquals("Launch on today must issue 1 all|today request (not 2)", 1, todayCalls.get())
      assertEquals("Launch on today must issue 1 all|yesterday request", 1, yesterdayCalls.get())

      // Tapping Live screen right away while cache is fresh should issue 0 network requests
      vm.refreshLiveTodayIfStale()
      runCurrent()
      assertEquals(1, todayCalls.get())
      assertEquals(1, yesterdayCalls.get())

      // Explicit refresh() on today fires ONE unified today+live request pair (1 today + 1 yesterday)
      nowMs = 20_000L
      vm.refresh()
      vm.screenState.first { !it.isRefreshing && !it.isRefreshingLive && todayCalls.get() >= 2 }
      assertEquals(2, todayCalls.get())
      assertEquals(2, yesterdayCalls.get())

      // Explicit refreshLiveToday() fires ONE unified request pair
      nowMs = 30_000L
      vm.refreshLiveToday()
      vm.screenState.first { !it.isRefreshingLive && todayCalls.get() >= 3 }
      assertEquals(3, todayCalls.get())
      assertEquals(3, yesterdayCalls.get())
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchesViewModel refreshLiveToday cancels superseded job and ignores stale delayed result`() = runTest {
    val todayParam = MatchDay.today().toApiDateParam()
    val slowStarted = CompletableDeferred<Unit>()
    val slowGate = CompletableDeferred<Unit>()
    val fastDone = CompletableDeferred<Unit>()
    val callCounter = java.util.concurrent.atomic.AtomicInteger(0)

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        if (dates != todayParam) return EspnScoreboardResponse()
        return when (callCounter.incrementAndGet()) {
          1 -> scoreboardWithEvent(eventId = "m_sup", homeScore = "0", awayScore = "0", displayClock = "10'", clock = 600.0)
          2 -> {
            slowStarted.complete(Unit)
            slowGate.await()
            scoreboardWithEvent(eventId = "m_sup", homeScore = "1", awayScore = "0", displayClock = "25'", clock = 1500.0)
          }
          else -> {
            val res = scoreboardWithEvent(eventId = "m_sup", homeScore = "3", awayScore = "1", displayClock = "70'", clock = 4200.0)
            fastDone.complete(Unit)
            res
          }
        }
      }
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    var nowMs = 10_000L
    val repo = FootballRepository(api = api, scores365Api = null, clock = { nowMs })
    val store = ViewModelStore()
    val vm = MatchesViewModel(repo, createTestPreferencesRepo(backgroundScope))
    store.put("p2_supersede_vm", vm)
    try {
      vm.screenState.first { it.uiState is MatchesUiState.Success }

      nowMs = 20_000L
      vm.refreshLiveToday()
      slowStarted.await()

      // Supersede with a newer manual refresh before slow call completes
      nowMs = 30_000L
      vm.refreshLiveToday()
      fastDone.await()
      slowGate.complete(Unit)

      val latestState = vm.screenState.first { state ->
        !state.isRefreshingLive &&
          (state.liveTodayUiState as? MatchesUiState.Success)
            ?.leagueGroups?.flatMap { it.matches }?.firstOrNull()?.homeTeam?.score == 3
      }
      val liveMatch = latestState.liveTodayGroups.flatMap { it.matches }.single()
      assertEquals(3, liveMatch.homeTeam.score)
      assertEquals(1, liveMatch.awayTeam.score)
      assertFalse(latestState.isRefreshingLive)
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchesViewModel updates LIVE scores, pauses polling in background, and stops polling once match finishes`() = runTest {
    val todayParam = MatchDay.today().toApiDateParam()
    var step = 0
    var nowMs = 10_000L
    val todayCalls = java.util.concurrent.atomic.AtomicInteger(0)

    val stubApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/scoreboard?dates=$dates"
        val body = if (dates != todayParam) {
          EspnScoreboardResponse()
        } else {
          todayCalls.incrementAndGet()
          when (step) {
            0 -> scoreboardWithEvent(eventId = "m_life", homeScore = "1", awayScore = "0", state = "in", statusName = "STATUS_FIRST_HALF", displayClock = "40'", clock = 2400.0)
            1 -> scoreboardWithEvent(eventId = "m_life", homeScore = "2", awayScore = "1", state = "in", statusName = "STATUS_SECOND_HALF", displayClock = "85'", clock = 5100.0)
            else -> scoreboardWithEvent(eventId = "m_life", homeScore = "2", awayScore = "1", state = "post", statusName = "STATUS_FULL_TIME", displayClock = "FT", clock = 5400.0)
          }
        }
        val req = okhttp3.Request.Builder().url(url).build()
        val okResp = okhttp3.Response.Builder()
          .request(req)
          .protocol(okhttp3.Protocol.HTTP_1_1)
          .code(200)
          .message("OK")
          .receivedResponseAtMillis(nowMs)
          .networkResponse(
            okhttp3.Response.Builder()
              .request(req)
              .protocol(okhttp3.Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .receivedResponseAtMillis(nowMs)
              .build(),
          )
          .build()
        return retrofit2.Response.success(body, okResp)
      }

      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) =
        retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getMatchSummary(league: String, eventId: String) =
        retrofit2.Response.success(EspnMatchSummaryResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) =
        retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) =
        retrofit2.Response.success(EspnStandingsResponse())
    }

    val repo = FootballRepository(api = stubApi, scores365Api = null, rawApi = rawApi, clock = { nowMs })
    val store = ViewModelStore()
    val vm = MatchesViewModel(repo, createTestPreferencesRepo(backgroundScope))
    store.put("p2_poll_vm", vm)
    try {
      vm.screenState.first { it.uiState is MatchesUiState.Success }
      assertEquals(1, todayCalls.get())

      // Background app -> advancing 45s MUST NOT poll
      vm.setForegroundActive(false)
      nowMs = 60_000L
      advanceTimeBy(46_000L)
      runCurrent()
      assertEquals("Background app must not run auto-refresh loop calls", 1, todayCalls.get())

      // Return to foreground with stale sync (>30s) -> resumes & sees updated 2-1 score
      step = 1
      nowMs = 110_000L
      vm.setForegroundActive(true)
      val updatedState = vm.screenState.first { state ->
        (state.uiState as? MatchesUiState.Success)
          ?.leagueGroups?.flatMap { it.matches }?.firstOrNull()?.homeTeam?.score == 2
      }
      assertEquals(1, updatedState.liveTodayCount)
      val callsAfterResume = todayCalls.get()

      // Next 45s live tick finishes the match (FINISHED)
      step = 2
      nowMs = 160_000L
      advanceTimeBy(46_000L)
      val finishedState = vm.screenState.first { state ->
        (state.uiState as? MatchesUiState.Success)
          ?.leagueGroups?.flatMap { it.matches }?.firstOrNull()?.status == MatchStatus.FINISHED
      }
      assertEquals(0, finishedState.liveTodayCount)
      val callsAtFinish = todayCalls.get()
      assertTrue(callsAtFinish > callsAfterResume)

      // Subsequent 45s ticks MUST stop polling once all today/live matches have ended
      nowMs = 260_000L
      advanceTimeBy(95_000L)
      runCurrent()
      assertEquals("Polling must stop after match ends", callsAtFinish, todayCalls.get())
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchesViewModel preserves valid cache on disconnect, debounces flapping, and recovers cleanly`() = runTest {
    val todayParam = MatchDay.today().toApiDateParam()
    var step = 0
    val todayCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val onlineFlow = MutableStateFlow(true)
    val observer = object : ConnectivityObserver {
      override fun isOnline(): Boolean = onlineFlow.value
      override fun observeIsOnline(): Flow<Boolean> = onlineFlow
    }

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        if (dates != todayParam) return EspnScoreboardResponse()
        todayCalls.incrementAndGet()
        return if (step == 0) {
          scoreboardWithEvent(eventId = "m_rec", homeScore = "1", awayScore = "0", state = "in", statusName = "STATUS_FIRST_HALF", displayClock = "30'")
        } else {
          scoreboardWithEvent(eventId = "m_rec", homeScore = "2", awayScore = "0", state = "in", statusName = "STATUS_SECOND_HALF", displayClock = "60'")
        }
      }
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    var nowMs = 10_000L
    val repo = FootballRepository(api = api, scores365Api = null, clock = { nowMs })
    val store = ViewModelStore()
    val vm = MatchesViewModel(repo, createTestPreferencesRepo(backgroundScope), observer)
    store.put("p2_rec_vm", vm)
    try {
      vm.screenState.first { it.uiState is MatchesUiState.Success }
      assertEquals(1, todayCalls.get())

      // Temporary offline drop preserves cached UI & data
      onlineFlow.value = false
      advanceTimeBy(400L)
      runCurrent()
      val duringOffline = vm.screenState.value
      assertTrue(duringOffline.uiState is MatchesUiState.Success)
      assertFalse(duringOffline.requiresOnlineConnection)
      assertEquals(1, repo.getCachedMatchesForDate(MatchDay.today())?.size)

      // Rapid network flapping within debounce window (<350ms) should collapse into ONE recovery
      step = 1
      nowMs = 60_000L
      onlineFlow.value = true
      advanceTimeBy(100L)
      onlineFlow.value = false
      advanceTimeBy(100L)
      onlineFlow.value = true
      advanceTimeBy(400L)

      val recovered = vm.screenState.first { state ->
        (state.uiState as? MatchesUiState.Success)
          ?.leagueGroups?.flatMap { it.matches }?.firstOrNull()?.homeTeam?.score == 2
      }
      assertEquals(2, (recovered.uiState as MatchesUiState.Success).leagueGroups.flatMap { it.matches }.single().homeTeam.score)
      assertEquals("Debounced flapping must trigger only 1 recovery request", 2, todayCalls.get())
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchDetailViewModel skips redundant init fetch on fresh LIVE cache, supersedes slow refresh, pauses inactive, and stops on FINISHED`() = runTest {
    val onlineFlow = MutableStateFlow(true)
    val observer = object : ConnectivityObserver {
      override fun isOnline(): Boolean = onlineFlow.value
      override fun observeIsOnline(): Flow<Boolean> = onlineFlow
    }
    var summaryState = "in"
    var summaryScore = "1"
    val summaryCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val slowGate = CompletableDeferred<Unit>()
    val slowStarted = CompletableDeferred<Unit>()
    var holdThirdCall = false

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        val count = summaryCalls.incrementAndGet()
        if (holdThirdCall && count == 2) {
          slowStarted.complete(Unit)
          slowGate.await()
          return EspnMatchSummaryResponse(
            header = EspnSummaryHeaderDto(
              id = eventId,
              league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
              competitions = listOf(
                EspnCompetitionDto(
                  id = eventId,
                  date = "2026-12-21T17:00Z",
                  status = EspnStatusDto(clock = 2400.0, displayClock = "40'", type = EspnStatusTypeDto(state = "in", name = "STATUS_FIRST_HALF")),
                  competitors = listOf(
                    EspnCompetitorDto(homeAway = "home", score = "99", team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                    EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "20", displayName = "Chelsea")),
                  ),
                ),
              ),
            ),
          )
        }
        return EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = "2026-12-21T17:00Z",
                status = EspnStatusDto(
                  clock = 3600.0,
                  displayClock = if (summaryState == "post") "FT" else "60'",
                  type = EspnStatusTypeDto(
                    state = summaryState,
                    name = if (summaryState == "post") "STATUS_FULL_TIME" else "STATUS_SECOND_HALF",
                    completed = summaryState == "post",
                  ),
                ),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", score = summaryScore, team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                  EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "20", displayName = "Chelsea")),
                ),
              ),
            ),
          ),
        )
      }
    }

    var nowMs = 10_000L
    val repo = FootballRepository(api = api, scores365Api = null, clock = { nowMs })
    // Warm up LIVE detail cache at t=10s
    repo.getMatchDetail("eng.1", "ev_detail_p2", forceRefresh = true).getOrThrow()
    assertEquals(1, summaryCalls.get())

    // Opening MatchDetailViewModel at t=15s (age 5s < 25s LIVE TTL) skips duplicate initial network call
    nowMs = 15_000L
    val store = ViewModelStore()
    val vm = MatchDetailViewModel(repo, "eng.1", "ev_detail_p2", observer)
    store.put("p2_detail_vm", vm)
    try {
      val initialSuccess = vm.uiState.first { it is MatchDetailUiState.Success } as MatchDetailUiState.Success
      assertEquals(1, initialSuccess.data.match.homeTeam.score)
      assertEquals("Fresh cached LIVE detail must not trigger redundant init call", 1, summaryCalls.get())

      // Slow manual refresh superseded by faster newer refresh
      holdThirdCall = true
      summaryScore = "2"
      nowMs = 45_000L
      vm.refresh()
      slowStarted.await()
      holdThirdCall = false
      nowMs = 46_000L
      vm.refresh()
      slowGate.complete(Unit)

      val refreshed = vm.uiState.first { state ->
        state is MatchDetailUiState.Success && !state.isRefreshing && state.data.match.homeTeam.score == 2
      } as MatchDetailUiState.Success
      assertEquals(2, refreshed.data.match.homeTeam.score)

      // Pausing auto-refresh suppresses background 30s tick
      val callsBeforePause = summaryCalls.get()
      vm.setActiveForAutoRefresh(false)
      nowMs = 80_000L
      advanceTimeBy(35_000L)
      runCurrent()
      assertEquals("Inactive MatchDetailViewModel must not poll", callsBeforePause, summaryCalls.get())

      // Resuming auto-refresh fetches stale LIVE detail that finishes (FINISHED), then stops polling forever
      summaryState = "post"
      summaryScore = "3"
      nowMs = 120_000L
      vm.setActiveForAutoRefresh(true)
      val finishedDetail = vm.uiState.first { state ->
        state is MatchDetailUiState.Success && state.data.match.status == MatchStatus.FINISHED
      } as MatchDetailUiState.Success
      assertEquals(3, finishedDetail.data.match.homeTeam.score)
      val callsAfterFinish = summaryCalls.get()

      nowMs = 200_000L
      advanceTimeBy(65_000L)
      runCurrent()
      assertEquals("MatchDetailViewModel must stop polling once FINISHED", callsAfterFinish, summaryCalls.get())
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchDetailViewModel rechecks POSTPONED ABANDONED slowly and polls SUSPENDED back to LIVE`() = runTest {
    var mode = "postponed"
    var nowMs = 10_000L
    val calls = java.util.concurrent.atomic.AtomicInteger(0)

    val stubApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String) = retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) = retrofit2.Response.success(EspnStandingsResponse())
      override suspend fun getMatchSummary(league: String, eventId: String): retrofit2.Response<EspnMatchSummaryResponse> {
        calls.incrementAndGet()
        val (state, name, clockSec) = when (mode) {
          "postponed" -> Triple("post", "STATUS_POSTPONED", 0.0)
          "rescheduled" -> Triple("pre", "STATUS_SCHEDULED", 0.0)
          "suspended" -> Triple("in", "STATUS_SUSPENDED", 1800.0)
          "live" -> Triple("in", "STATUS_FIRST_HALF", 1900.0)
          else -> Triple("post", "STATUS_ABANDONED", 1800.0)
        }
        val body = EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = "2026-12-24T20:00Z",
                status = EspnStatusDto(clock = clockSec, displayClock = if (mode == "live") "32'" else "", type = EspnStatusTypeDto(state = state, name = name)),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", score = if (mode == "live" || mode == "suspended") "1" else "0", team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                  EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "20", displayName = "Chelsea")),
                ),
              ),
            ),
          ),
        )
        val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/summary?event=$eventId"
        val req = okhttp3.Request.Builder().url(url).build()
        val okResp = okhttp3.Response.Builder()
          .request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
          .receivedResponseAtMillis(nowMs)
          .networkResponse(
            okhttp3.Response.Builder().request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
              .receivedResponseAtMillis(nowMs).build(),
          ).build()
        return retrofit2.Response.success(body, okResp)
      }
    }

    val repo = FootballRepository(api = stubApi, scores365Api = null, rawApi = rawApi, clock = { nowMs })
    val store = ViewModelStore()
    val vm = MatchDetailViewModel(repo, "eng.1", "ev_status_flows")
    store.put("p2_status_vm", vm)
    try {
      // 1. POSTPONED -> does NOT fast-poll at 60s, DOES recheck at 4 min and detects reschedule to UPCOMING
      val initialPostponed = vm.uiState.first { it is MatchDetailUiState.Success } as MatchDetailUiState.Success
      assertEquals(MatchStatus.POSTPONED, initialPostponed.data.match.status)
      assertEquals(1, calls.get())

      nowMs = 70_000L
      advanceTimeBy(60_000L)
      runCurrent()
      assertEquals("POSTPONED must not fast-poll after 60s", 1, calls.get())

      mode = "rescheduled"
      nowMs = 260_000L
      advanceTimeBy(185_000L)
      val rescheduled = vm.uiState.first {
        it is MatchDetailUiState.Success && it.data.match.status == MatchStatus.UPCOMING
      } as MatchDetailUiState.Success
      assertEquals(MatchStatus.UPCOMING, rescheduled.data.match.status)

      // 2. SUSPENDED -> polls at 50s (slower than LIVE) and detects return to LIVE
      mode = "suspended"
      nowMs = 300_000L
      vm.refresh()
      vm.uiState.first { it is MatchDetailUiState.Success && it.data.match.status == MatchStatus.SUSPENDED }
      val callsAtSuspended = calls.get()

      mode = "live"
      nowMs = 355_000L
      advanceTimeBy(52_000L)
      val backToLive = vm.uiState.first {
        it is MatchDetailUiState.Success && it.data.match.status == MatchStatus.LIVE
      } as MatchDetailUiState.Success
      assertEquals(MatchStatus.LIVE, backToLive.data.match.status)
      assertTrue(calls.get() > callsAtSuspended)

      // 3. ABANDONED -> does NOT poll at 60s, DOES recheck at 5 min
      mode = "abandoned"
      nowMs = 400_000L
      vm.refresh()
      vm.uiState.first { it is MatchDetailUiState.Success && it.data.match.status == MatchStatus.ABANDONED }
      val callsAtAbandoned = calls.get()

      nowMs = 460_000L
      advanceTimeBy(60_000L)
      runCurrent()
      assertEquals("ABANDONED must not fast-poll after 60s", callsAtAbandoned, calls.get())

      mode = "rescheduled"
      nowMs = 710_000L
      advanceTimeBy(245_000L)
      val abandonedRechecked = vm.uiState.first {
        it is MatchDetailUiState.Success && it.data.match.status == MatchStatus.UPCOMING
      } as MatchDetailUiState.Success
      assertEquals(MatchStatus.UPCOMING, abandonedRechecked.data.match.status)
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchesViewModel tracks delayed UPCOMING past 10m and SUSPENDED matches`() = runTest {
    val todayParam = MatchDay.today().toApiDateParam()
    var step = 0
    val nowBase = 1_700_000_000_000L
    var nowMs = nowBase
    val delayedKickoffIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", java.util.Locale.US).apply {
      timeZone = java.util.TimeZone.getTimeZone("UTC")
    }.format(java.util.Date(nowBase - 35 * 60_000L)) // 35 minutes past scheduled kickoff!
    val todayCalls = java.util.concurrent.atomic.AtomicInteger(0)

    val stubApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/scoreboard?dates=$dates"
        val body = if (dates != todayParam) {
          EspnScoreboardResponse()
        } else {
          todayCalls.incrementAndGet()
          val (state, name, score) = when (step) {
            0 -> Triple("pre", "STATUS_SCHEDULED", "0")
            1 -> Triple("in", "STATUS_SUSPENDED", "1")
            else -> Triple("in", "STATUS_SECOND_HALF", "2")
          }
          EspnScoreboardResponse(
            events = listOf(
              EspnEventDto(
                id = "m_delayed_susp",
                date = delayedKickoffIso,
                league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "m_delayed_susp",
                    date = delayedKickoffIso,
                    status = EspnStatusDto(clock = 0.0, displayClock = "", type = EspnStatusTypeDto(state = state, name = name)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", score = score, team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                      EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "20", displayName = "Chelsea")),
                    ),
                  ),
                ),
              ),
            ),
          )
        }
        val req = okhttp3.Request.Builder().url(url).build()
        val okResp = okhttp3.Response.Builder()
          .request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
          .receivedResponseAtMillis(nowMs)
          .networkResponse(
            okhttp3.Response.Builder().request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
              .receivedResponseAtMillis(nowMs).build(),
          ).build()
        return retrofit2.Response.success(body, okResp)
      }
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getMatchSummary(league: String, eventId: String) = retrofit2.Response.success(EspnMatchSummaryResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) = retrofit2.Response.success(EspnStandingsResponse())
    }

    val repo = FootballRepository(api = stubApi, scores365Api = null, rawApi = rawApi, clock = { nowMs })
    val store = ViewModelStore()
    val vm = MatchesViewModel(repo, createTestPreferencesRepo(backgroundScope))
    store.put("p2_delay_vm", vm)
    try {
      vm.screenState.first { it.uiState is MatchesUiState.Success }
      assertEquals(1, todayCalls.get())

      // Delayed UPCOMING (35m overdue) must still poll after 60s and detect transition to SUSPENDED
      step = 1
      nowMs += 65_000L
      advanceTimeBy(62_000L)
      val suspendedState = vm.screenState.first { state ->
        (state.uiState as? MatchesUiState.Success)?.leagueGroups?.flatMap { it.matches }?.firstOrNull()?.status == MatchStatus.SUSPENDED
      }
      assertEquals(MatchStatus.SUSPENDED, (suspendedState.uiState as MatchesUiState.Success).leagueGroups.flatMap { it.matches }.single().status)

      // SUSPENDED must still poll after 60s and detect transition back to LIVE
      step = 2
      nowMs += 65_000L
      advanceTimeBy(62_000L)
      val liveState = vm.screenState.first { state ->
        (state.uiState as? MatchesUiState.Success)?.leagueGroups?.flatMap { it.matches }?.firstOrNull()?.status == MatchStatus.LIVE
      }
      assertEquals(2, (liveState.uiState as MatchesUiState.Success).leagueGroups.flatMap { it.matches }.single().homeTeam.score)
    } finally {
      store.clear()
    }
  }

  @Test
  fun `background reconnect stays pending and recovers on foreground return for MatchesViewModel and MatchDetailViewModel`() = runTest {
    val todayParam = MatchDay.today().toApiDateParam()
    var step = 0
    var nowMs = 10_000L
    val todayCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val summaryCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val onlineFlow = MutableStateFlow(true)
    val observer = object : ConnectivityObserver {
      override fun isOnline(): Boolean = onlineFlow.value
      override fun observeIsOnline(): Flow<Boolean> = onlineFlow
    }

    val stubApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/scoreboard?dates=$dates"
        val body = if (dates != todayParam) EspnScoreboardResponse() else {
          todayCalls.incrementAndGet()
          scoreboardWithEvent("m_bg_rec", if (step == 0) "0" else "2", "0", "in", "STATUS_FIRST_HALF", "30'")
        }
        val req = okhttp3.Request.Builder().url(url).build()
        val okResp = okhttp3.Response.Builder().request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
          .receivedResponseAtMillis(nowMs)
          .networkResponse(okhttp3.Response.Builder().request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK").receivedResponseAtMillis(nowMs).build()).build()
        return retrofit2.Response.success(body, okResp)
      }
      override suspend fun getMatchSummary(league: String, eventId: String): retrofit2.Response<EspnMatchSummaryResponse> {
        summaryCalls.incrementAndGet()
        val body = EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = "2026-12-24T18:00Z",
                status = EspnStatusDto(clock = 1800.0, displayClock = "30'", type = EspnStatusTypeDto(state = "in", name = "STATUS_FIRST_HALF")),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", score = if (step == 0) "0" else "2", team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                  EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "20", displayName = "Chelsea")),
                ),
              ),
            ),
          ),
        )
        val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/summary?event=$eventId"
        val req = okhttp3.Request.Builder().url(url).build()
        val okResp = okhttp3.Response.Builder().request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
          .receivedResponseAtMillis(nowMs)
          .networkResponse(okhttp3.Response.Builder().request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK").receivedResponseAtMillis(nowMs).build()).build()
        return retrofit2.Response.success(body, okResp)
      }
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) = retrofit2.Response.success(EspnStandingsResponse())
    }

    val repo = FootballRepository(api = stubApi, scores365Api = null, rawApi = rawApi, clock = { nowMs })
    val store = ViewModelStore()
    val matchesVm = MatchesViewModel(repo, createTestPreferencesRepo(backgroundScope), observer)
    val detailVm = MatchDetailViewModel(repo, "eng.1", "m_bg_rec", observer)
    store.put("bg_rec_matches", matchesVm)
    store.put("bg_rec_detail", detailVm)
    try {
      matchesVm.screenState.first { it.uiState is MatchesUiState.Success }
      detailVm.uiState.first { it is MatchDetailUiState.Success }
      val initialTodayCalls = todayCalls.get()
      val initialSummaryCalls = summaryCalls.get()

      // Go to background -> disconnect -> reconnect while STILL in background
      matchesVm.setForegroundActive(false)
      detailVm.setActiveForAutoRefresh(false)
      onlineFlow.value = false
      advanceTimeBy(400L)
      runCurrent()

      step = 1
      nowMs = 20_000L // Within normal TTL so recovery MUST come from pendingReconnectRecovery flag!
      onlineFlow.value = true
      advanceTimeBy(400L)
      runCurrent()

      assertEquals("No background recovery call allowed for MatchesViewModel", initialTodayCalls, todayCalls.get())
      assertEquals("No background recovery call allowed for MatchDetailViewModel", initialSummaryCalls, summaryCalls.get())

      // Return to foreground -> pending reconnect recovery fires immediately for BOTH ViewModels
      matchesVm.setForegroundActive(true)
      detailVm.setActiveForAutoRefresh(true)

      val recoveredMatches = matchesVm.screenState.first { state ->
        (state.uiState as? MatchesUiState.Success)?.leagueGroups?.flatMap { it.matches }?.firstOrNull()?.homeTeam?.score == 2
      }
      val recoveredDetail = detailVm.uiState.first { state ->
        state is MatchDetailUiState.Success && state.data.match.homeTeam.score == 2
      } as MatchDetailUiState.Success
      assertEquals(2, (recoveredMatches.uiState as MatchesUiState.Success).leagueGroups.flatMap { it.matches }.single().homeTeam.score)
      assertEquals(2, recoveredDetail.data.match.homeTeam.score)
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchesViewModel refreshes stale cache after long background pause even without prior LIVE match and avoids duplicate polling on tab switches`() = runTest {
    val todayParam = MatchDay.today().toApiDateParam()
    var step = 0
    var nowMs = 10_000L
    val todayCalls = java.util.concurrent.atomic.AtomicInteger(0)

    val stubApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/scoreboard?dates=$dates"
        val body = if (dates != todayParam) EspnScoreboardResponse() else {
          todayCalls.incrementAndGet()
          when (step) {
            0 -> scoreboardWithEvent("m_idle", "0", "0", "post", "STATUS_FULL_TIME", "FT")
            1 -> scoreboardWithEvent("m_idle", "1", "0", "in", "STATUS_FIRST_HALF", "10'")
            else -> scoreboardWithEvent("m_idle", "2", "0", "in", "STATUS_FIRST_HALF", "12'")
          }
        }
        val req = okhttp3.Request.Builder().url(url).build()
        val okResp = okhttp3.Response.Builder().request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
          .receivedResponseAtMillis(nowMs)
          .networkResponse(okhttp3.Response.Builder().request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK").receivedResponseAtMillis(nowMs).build()).build()
        return retrofit2.Response.success(body, okResp)
      }
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getMatchSummary(league: String, eventId: String) = retrofit2.Response.success(EspnMatchSummaryResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) = retrofit2.Response.success(EspnStandingsResponse())
    }

    val repo = FootballRepository(api = stubApi, scores365Api = null, rawApi = rawApi, clock = { nowMs })
    val store = ViewModelStore()
    val vm = MatchesViewModel(repo, createTestPreferencesRepo(backgroundScope))
    store.put("long_bg_vm", vm)
    try {
      vm.screenState.first { it.uiState is MatchesUiState.Success }
      assertEquals(1, todayCalls.get())

      // Go to background / another tab for longer than idle TTL (180s)
      vm.setForegroundActive(false)
      step = 1
      nowMs = 250_000L
      advanceTimeBy(95_000L)
      runCurrent()
      assertEquals("Must not poll while inactive on another tab", 1, todayCalls.get())

      // Toggle back to Matches tab -> stale cache triggers refresh even though old list had only FINISHED
      vm.setForegroundActive(true)
      val refreshed = vm.screenState.first { state ->
        (state.uiState as? MatchesUiState.Success)?.leagueGroups?.flatMap { it.matches }?.firstOrNull()?.status == MatchStatus.LIVE
      }
      assertEquals(1, refreshed.liveTodayCount)
      assertEquals(2, todayCalls.get())

      // Rapid tab switches must NOT create duplicate polling loops (exactly 1 request per 45s tick)
      vm.setForegroundActive(false)
      vm.setForegroundActive(true)
      vm.setForegroundActive(false)
      vm.setForegroundActive(true)
      runCurrent()
      val beforeTick = todayCalls.get()
      assertEquals("Fresh tab switch must not issue extra call", 2, beforeTick)

      step = 2
      nowMs = 300_000L
      advanceTimeBy(46_000L)
      vm.screenState.first { state ->
        (state.uiState as? MatchesUiState.Success)?.leagueGroups?.flatMap { it.matches }?.firstOrNull()?.homeTeam?.score == 2
      }
      assertEquals("Exactly 1 polling request per 45s tick after tab switches", beforeTick + 1, todayCalls.get())
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchesViewModel handles midnight day rollover with pending reconnect recovery and in foreground without active matches`() = runTest {
    val day1 = MatchDay(2026, 12, 24)
    val day2 = MatchDay(2026, 12, 25)
    val day3 = MatchDay(2026, 12, 26)
    var currentDay = day1
    var nowMs = 10_000L
    val dayCalls = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicInteger>()
    val onlineFlow = MutableStateFlow(true)
    val observer = object : ConnectivityObserver {
      override fun isOnline(): Boolean = onlineFlow.value
      override fun observeIsOnline(): Flow<Boolean> = onlineFlow
    }

    val stubApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/scoreboard?dates=$dates"
        val body = when (dates) {
          day1.toApiDateParam() -> {
            dayCalls.computeIfAbsent(dates) { java.util.concurrent.atomic.AtomicInteger(0) }.incrementAndGet()
            scoreboardWithEvent("m_day1", "1", "0", "post", "STATUS_FULL_TIME", "FT")
          }
          day2.toApiDateParam() -> {
            dayCalls.computeIfAbsent(dates) { java.util.concurrent.atomic.AtomicInteger(0) }.incrementAndGet()
            scoreboardWithEvent("m_day2", "0", "0", "post", "STATUS_FULL_TIME", "FT")
          }
          day3.toApiDateParam() -> {
            dayCalls.computeIfAbsent(dates) { java.util.concurrent.atomic.AtomicInteger(0) }.incrementAndGet()
            scoreboardWithEvent("m_day3", "0", "0", "post", "STATUS_FULL_TIME", "FT")
          }
          else -> EspnScoreboardResponse()
        }
        val req = okhttp3.Request.Builder().url(url).build()
        val okResp = okhttp3.Response.Builder().request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
          .receivedResponseAtMillis(nowMs)
          .networkResponse(okhttp3.Response.Builder().request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK").receivedResponseAtMillis(nowMs).build()).build()
        return retrofit2.Response.success(body, okResp)
      }

      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getMatchSummary(league: String, eventId: String) = retrofit2.Response.success(EspnMatchSummaryResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) = retrofit2.Response.success(EspnStandingsResponse())
    }

    val repo = FootballRepository(api = stubApi, scores365Api = null, rawApi = rawApi, clock = { nowMs })
    val store = ViewModelStore()
    val vm = MatchesViewModel(
      repository = repo,
      preferencesRepository = createTestPreferencesRepo(backgroundScope),
      connectivityObserver = observer,
      todayProvider = { currentDay },
    )
    store.put("rollover_vm", vm)
    try {
      val s1 = vm.screenState.first { it.uiState is MatchesUiState.Success }
      assertEquals(day1, s1.selectedDate)

      // Pre-warm day2 cache so rollover refresh MUST NOT be skipped when combined with reconnect recovery
      repo.getMatchesForDate(day2, forceRefresh = true).getOrThrow()
      val preDay2Calls = dayCalls[day2.toApiDateParam()]?.get() ?: 0

      // Background + offline -> midnight rollover to day2 -> online reconnect in background -> return foreground
      vm.setForegroundActive(false)
      onlineFlow.value = false
      advanceTimeBy(400L)
      runCurrent()

      currentDay = day2
      nowMs = 20_000L
      onlineFlow.value = true
      advanceTimeBy(400L)
      runCurrent()

      vm.setForegroundActive(true)
      val s2 = vm.screenState.first { state ->
        state.selectedDate == day2 &&
          (state.uiState as? MatchesUiState.Success)?.leagueGroups?.flatMap { it.matches }?.any { it.id == "m_day2" } == true
      }
      assertEquals(day2, s2.selectedDate)
      assertTrue("Day rollover + pending reconnect must force-refresh day2", (dayCalls[day2.toApiDateParam()]?.get() ?: 0) > preDay2Calls)

      // Continuous foreground rollover to day3 with NO active (LIVE/SUSPENDED) matches
      currentDay = day3
      nowMs = 70_000L
      advanceTimeBy(46_000L)
      val s3 = vm.screenState.first { state ->
        state.selectedDate == day3 &&
          (state.uiState as? MatchesUiState.Success)?.leagueGroups?.flatMap { it.matches }?.any { it.id == "m_day3" } == true
      }
      assertEquals(day3, s3.selectedDate)
      assertEquals(1, dayCalls[day3.toApiDateParam()]?.get() ?: 0)
    } finally {
      store.clear()
    }
  }

  private fun testSummaryPayload(
    eventId: String,
    homeScore: String,
    awayScore: String,
    displayClock: String,
    clockSeconds: Double,
  ): EspnMatchSummaryResponse = EspnMatchSummaryResponse(
    header = EspnSummaryHeaderDto(
      id = eventId,
      league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
      competitions = listOf(
        EspnCompetitionDto(
          id = eventId,
          date = "2026-12-24T18:00Z",
          status = EspnStatusDto(
            clock = clockSeconds,
            displayClock = displayClock,
            type = EspnStatusTypeDto(state = "in", name = "STATUS_FIRST_HALF"),
          ),
          competitors = listOf(
            EspnCompetitorDto(homeAway = "home", score = homeScore, team = EspnTeamDto(id = "10", displayName = "Arsenal")),
            EspnCompetitorDto(homeAway = "away", score = awayScore, team = EspnTeamDto(id = "20", displayName = "Chelsea")),
          ),
        ),
      ),
    ),
  )

  @Test
  fun `MatchDetailViewModel recovers from sub-350ms foreground disconnect even when LIVE cache is fresh`() = runTest {
    val onlineFlow = MutableStateFlow(true)
    val observer = object : ConnectivityObserver {
      override fun isOnline(): Boolean = onlineFlow.value
      override fun observeIsOnline(): Flow<Boolean> = onlineFlow
    }
    var nowMs = 10_000L
    var step = 0
    val summaryCalls = java.util.concurrent.atomic.AtomicInteger(0)

    val stubApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String) = retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) = retrofit2.Response.success(EspnStandingsResponse())
      override suspend fun getMatchSummary(league: String, eventId: String): retrofit2.Response<EspnMatchSummaryResponse> {
        summaryCalls.incrementAndGet()
        val body = if (step == 0) {
          testSummaryPayload(eventId = eventId, homeScore = "1", awayScore = "0", displayClock = "30'", clockSeconds = 1800.0)
        } else {
          testSummaryPayload(eventId = eventId, homeScore = "2", awayScore = "0", displayClock = "42'", clockSeconds = 2520.0)
        }
        val req = okhttp3.Request.Builder().url("https://example.com/summary/$eventId").build()
        val okResp = okhttp3.Response.Builder()
          .request(req)
          .protocol(okhttp3.Protocol.HTTP_1_1)
          .code(200)
          .message("OK")
          .receivedResponseAtMillis(nowMs)
          .networkResponse(
            okhttp3.Response.Builder()
              .request(req)
              .protocol(okhttp3.Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .receivedResponseAtMillis(nowMs)
              .build(),
          ).build()
        return retrofit2.Response.success(body, okResp)
      }
    }

    val repo = FootballRepository(api = stubApi, scores365Api = null, rawApi = rawApi, clock = { nowMs })
    val store = ViewModelStore()
    val vm = MatchDetailViewModel(repo, "eng.1", "m_short_fg", observer)
    store.put("md_short_fg", vm)
    try {
      val initial = vm.uiState.first { it is MatchDetailUiState.Success } as MatchDetailUiState.Success
      assertEquals(1, initial.data.match.homeTeam.score)
      assertEquals(1, summaryCalls.get())

      // Sub-350ms offline -> online blip while cache is strictly fresh (nowMs = 15_000L < 25s TTL)
      step = 1
      nowMs = 15_000L
      onlineFlow.value = false
      runCurrent()
      onlineFlow.value = true
      runCurrent()

      // Rapid second blip inside settle window must collapse into ONE recovery request
      onlineFlow.value = false
      runCurrent()
      onlineFlow.value = true
      advanceTimeBy(360L)

      val recovered = vm.uiState.first { state ->
        state is MatchDetailUiState.Success && state.data.match.homeTeam.score == 2
      } as MatchDetailUiState.Success
      assertEquals(2, recovered.data.match.homeTeam.score)
      assertEquals(42 * 60, recovered.data.match.liveClockSeconds)
      assertEquals(15_000L, recovered.data.match.clockFetchedAtMs)
      assertEquals("Coalesced short foreground reconnect must trigger exactly 1 recovery", 2, summaryCalls.get())
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchDetailViewModel keeps pendingReconnectRecovery after slow failure or cancellation and recovers cleanly`() = runTest {
    val onlineFlow = MutableStateFlow(true)
    val observer = object : ConnectivityObserver {
      override fun isOnline(): Boolean = onlineFlow.value
      override fun observeIsOnline(): Flow<Boolean> = onlineFlow
    }
    var nowMs = 10_000L
    val summaryCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val firstStarted = CompletableDeferred<Unit>()
    val firstGate = CompletableDeferred<Unit>()
    val secondStarted = CompletableDeferred<Unit>()
    val secondGate = CompletableDeferred<Unit>()
    val thirdStarted = CompletableDeferred<Unit>()
    val thirdGate = CompletableDeferred<Unit>()
    val cancelledSecond = CompletableDeferred<Unit>()

    val stubApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String) = retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) = retrofit2.Response.success(EspnStandingsResponse())
      override suspend fun getMatchSummary(league: String, eventId: String): retrofit2.Response<EspnMatchSummaryResponse> {
        val call = summaryCalls.incrementAndGet()
        when (call) {
          1 -> {
            firstStarted.complete(Unit)
            firstGate.await()
            throw java.io.IOException("slow initial failure")
          }
          2 -> {
            secondStarted.complete(Unit)
            try {
              secondGate.await()
            } catch (e: kotlinx.coroutines.CancellationException) {
              cancelledSecond.complete(Unit)
              throw e
            }
            throw java.io.IOException("should be cancelled")
          }
          3 -> {
            thirdStarted.complete(Unit)
            thirdGate.await()
            throw java.io.IOException("transient recovery failure")
          }
          else -> {
            val body = testSummaryPayload(eventId = eventId, homeScore = "3", awayScore = "1", displayClock = "70'", clockSeconds = 4200.0)
            val req = okhttp3.Request.Builder().url("https://example.com/summary/$eventId").build()
            val okResp = okhttp3.Response.Builder()
              .request(req)
              .protocol(okhttp3.Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .receivedResponseAtMillis(nowMs)
              .networkResponse(
                okhttp3.Response.Builder()
                  .request(req)
                  .protocol(okhttp3.Protocol.HTTP_1_1)
                  .code(200)
                  .message("OK")
                  .receivedResponseAtMillis(nowMs)
                  .build(),
              ).build()
            return retrofit2.Response.success(body, okResp)
          }
        }
      }
    }

    val repo = FootballRepository(api = stubApi, scores365Api = null, rawApi = rawApi, clock = { nowMs })
    val store = ViewModelStore()
    val vm = MatchDetailViewModel(repo, "eng.1", "m_keep_pending", observer)
    store.put("md_keep_pending", vm)
    try {
      suspend fun awaitStep(label: String, block: suspend () -> Unit) {
        try {
          kotlinx.coroutines.withContext(Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(3_000L) { block() }
          }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
          throw AssertionError("Timed out waiting for: $label (state=${vm.uiState.value}, calls=${summaryCalls.get()})", e)
        }
      }

      awaitStep("firstStarted") { firstStarted.await() }

      // Disconnect + reconnect while slow request #1 is in flight -> settle fires recovery #2
      // (cancelling stale request #1), then manual refresh cancels recovery #2 to prove cancellation != success
      onlineFlow.value = false
      runCurrent()
      onlineFlow.value = true
      firstGate.complete(Unit)
      advanceTimeBy(360L)
      runCurrent()
      awaitStep("secondStarted") { secondStarted.await() }
      vm.refresh()
      awaitStep("cancelledSecond") { cancelledSecond.await() }
      awaitStep("thirdStarted") { thirdStarted.await() }
      thirdGate.complete(Unit)
      awaitStep("Error state after third failure") { vm.uiState.first { it is MatchDetailUiState.Error } }

      // pendingReconnectRecovery must STILL be armed without needing another offline toggle!
      nowMs = 15_000L
      vm.setActiveForAutoRefresh(false)
      vm.setActiveForAutoRefresh(true)

      awaitStep("Success(score == 3) after foreground resume") {
        vm.uiState.first { state ->
          state is MatchDetailUiState.Success && state.data.match.homeTeam.score == 3
        }
      }
      val recovered = vm.uiState.value as MatchDetailUiState.Success
      assertEquals(3, recovered.data.match.homeTeam.score)
      assertEquals(4, summaryCalls.get())

      // Now that recovery SUCCEEDED, foreground re-entry within fresh TTL must NOT re-fetch
      nowMs = 16_000L
      vm.setActiveForAutoRefresh(false)
      vm.setActiveForAutoRefresh(true)
      runCurrent()
      assertEquals("pendingReconnectRecovery must clear after success", 4, summaryCalls.get())
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchesViewModel recovers from sub-350ms disconnect and second disconnect inside 1500ms cooldown without regressing score or clock`() = runTest {
    val todayParam = MatchDay.today().toApiDateParam()
    var step = 0
    var nowMs = 20_000L
    val todayCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val firstRecoveryDone = CompletableDeferred<Unit>()
    val secondRecoveryDone = CompletableDeferred<Unit>()
    val onlineFlow = MutableStateFlow(true)
    val observer = object : ConnectivityObserver {
      override fun isOnline(): Boolean = onlineFlow.value
      override fun observeIsOnline(): Flow<Boolean> = onlineFlow
    }

    val stubApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        if (dates != todayParam) return retrofit2.Response.success(EspnScoreboardResponse())
        val callNum = todayCalls.incrementAndGet()
        val (body, metaTs) = when (step) {
          0 -> scoreboardWithEvent(eventId = "m_cd", homeScore = "2", awayScore = "0", state = "in", statusName = "STATUS_SECOND_HALF", displayClock = "55'", clock = (55 * 60).toDouble()) to 20_000L
          1 -> scoreboardWithEvent(eventId = "m_cd", homeScore = "2", awayScore = "0", state = "in", statusName = "STATUS_SECOND_HALF", displayClock = "57'", clock = (57 * 60).toDouble()) to 20_500L
          else -> scoreboardWithEvent(eventId = "m_cd", homeScore = "1", awayScore = "0", state = "in", statusName = "STATUS_FIRST_HALF", displayClock = "40'", clock = (40 * 60).toDouble()) to 10_000L
        }
        val req = okhttp3.Request.Builder().url("https://example.com/scoreboard/$dates").build()
        val okResp = okhttp3.Response.Builder()
          .request(req)
          .protocol(okhttp3.Protocol.HTTP_1_1)
          .code(200)
          .message("OK")
          .receivedResponseAtMillis(metaTs)
          .networkResponse(
            okhttp3.Response.Builder()
              .request(req)
              .protocol(okhttp3.Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .receivedResponseAtMillis(metaTs)
              .build(),
          ).build()
        if (callNum == 2) firstRecoveryDone.complete(Unit)
        if (callNum == 3) secondRecoveryDone.complete(Unit)
        return retrofit2.Response.success(body, okResp)
      }
      override suspend fun getMatchSummary(league: String, eventId: String) = retrofit2.Response.success(EspnMatchSummaryResponse())
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) = retrofit2.Response.success(EspnStandingsResponse())
    }

    val repo = FootballRepository(api = stubApi, scores365Api = null, rawApi = rawApi, clock = { nowMs })
    val store = ViewModelStore()
    val vm = MatchesViewModel(repo, createTestPreferencesRepo(backgroundScope), observer)
    store.put("home_cd_vm", vm)
    try {
      vm.screenState.first { it.uiState is MatchesUiState.Success }
      assertEquals(1, todayCalls.get())

      // First sub-350ms disconnect -> reconnect
      step = 1
      nowMs = 20_500L
      onlineFlow.value = false
      runCurrent()
      onlineFlow.value = true
      advanceTimeBy(360L)
      runCurrent()
      firstRecoveryDone.await()

      val afterFirst = vm.screenState.first { state ->
        (state.uiState as? MatchesUiState.Success)
          ?.leagueGroups?.flatMap { it.matches }?.firstOrNull()?.liveClockSeconds == 57 * 60
      }
      assertEquals(2, todayCalls.get())
      assertEquals(2, (afterFirst.uiState as MatchesUiState.Success).leagueGroups.flatMap { it.matches }.single().homeTeam.score)

      // Second real disconnect inside 1500ms cooldown returning STALE snapshot (1 @ 40' @ 10_000L)
      step = 2
      nowMs = 21_000L
      onlineFlow.value = false
      runCurrent()
      onlineFlow.value = true
      advanceTimeBy(360L)
      runCurrent()
      secondRecoveryDone.await()
      val settled = vm.screenState.first { state ->
        (state.uiState as? MatchesUiState.Success)
          ?.leagueGroups?.flatMap { it.matches }?.firstOrNull()?.homeTeam?.score == 2
      }

      assertEquals("Second real disconnect inside 1500ms cooldown must still recover", 3, todayCalls.get())
      val afterSecond = settled.uiState as MatchesUiState.Success
      val match = afterSecond.leagueGroups.flatMap { it.matches }.single()
      assertEquals("Score must never regress on stale reconnect response", 2, match.homeTeam.score)
      assertEquals("Live clock must never regress on stale reconnect response", 57 * 60, match.liveClockSeconds)
      assertEquals("clockFetchedAtMs must remain paired with winning clock source", 20_500L, match.clockFetchedAtMs)
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchesViewModel keeps reconnect recovery pending after failed attempt and clears after success`() = runTest {
    val todayParam = MatchDay.today().toApiDateParam()
    var step = 0
    var nowMs = 10_000L
    val todayCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val step1Calls = java.util.concurrent.atomic.AtomicInteger(0)
    val expectedStep1Calls = 2 + (2 * com.example.data.remote.LeagueCatalog.trackedLeagues.size)
    val failedAttemptDone = CompletableDeferred<Unit>()
    val onlineFlow = MutableStateFlow(true)
    val observer = object : ConnectivityObserver {
      override fun isOnline(): Boolean = onlineFlow.value
      override fun observeIsOnline(): Flow<Boolean> = onlineFlow
    }

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        if (step == 1) {
          if (league == "all" && dates == todayParam) {
            todayCalls.incrementAndGet()
          }
          if (step1Calls.incrementAndGet() >= expectedStep1Calls) {
            failedAttemptDone.complete(Unit)
          }
          throw java.io.IOException("transient reconnect failure")
        }
        if (dates != todayParam || league != "all") return EspnScoreboardResponse()
        todayCalls.incrementAndGet()
        return when (step) {
          0 -> scoreboardWithEvent(eventId = "m_retry_home", homeScore = "1", awayScore = "0", state = "in", statusName = "STATUS_FIRST_HALF", displayClock = "20'")
          else -> scoreboardWithEvent(eventId = "m_retry_home", homeScore = "2", awayScore = "0", state = "in", statusName = "STATUS_FIRST_HALF", displayClock = "25'")
        }
      }
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null, clock = { nowMs })
    val store = ViewModelStore()
    val vm = MatchesViewModel(repo, createTestPreferencesRepo(backgroundScope), observer)
    store.put("home_retry_vm", vm)
    try {
      suspend fun awaitHome(label: String, block: suspend () -> Unit) {
        try {
          kotlinx.coroutines.withContext(Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(3_000L) { block() }
          }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
          throw AssertionError("Timed out waiting for: $label (state=${vm.screenState.value.uiState}, calls=${todayCalls.get()})", e)
        }
      }

      awaitHome("initial Success") { vm.screenState.first { it.uiState is MatchesUiState.Success } }
      assertEquals(1, todayCalls.get())

      // Disconnect -> reconnect, first recovery fails
      step = 1
      nowMs = 11_000L
      onlineFlow.value = false
      runCurrent()
      onlineFlow.value = true
      advanceTimeBy(360L)
      runCurrent()
      awaitHome("failedAttemptDone") { failedAttemptDone.await() }
      awaitHome("failed attempt job settled") {
        while (vm.isReconnectRecoveryInFlight()) {
          kotlinx.coroutines.yield()
        }
      }
      assertEquals(2, todayCalls.get())
      assertTrue("Recovery flag must remain pending after failed attempt", vm.isReconnectRecoveryPending())
      // Cached data must remain intact
      assertEquals(1, (vm.screenState.value.uiState as MatchesUiState.Success).leagueGroups.flatMap { it.matches }.single().homeTeam.score)

      // Next foreground resume while online and fresh TTL must STILL retry because previous recovery failed
      step = 2
      nowMs = 12_000L
      vm.setForegroundActive(false)
      vm.setForegroundActive(true)

      awaitHome("recovered score == 2") {
        vm.screenState.first { state ->
          (state.uiState as? MatchesUiState.Success)
            ?.leagueGroups?.flatMap { it.matches }?.firstOrNull()?.homeTeam?.score == 2
        }
      }
      val recovered = vm.screenState.value
      assertEquals(2, (recovered.uiState as MatchesUiState.Success).leagueGroups.flatMap { it.matches }.single().homeTeam.score)
      assertEquals(3, todayCalls.get())
      assertFalse("Recovery flag must clear after success", vm.isReconnectRecoveryPending())

      // After recovery succeeded, another foreground resume within fresh TTL must NOT re-fetch
      nowMs = 13_000L
      vm.setForegroundActive(false)
      vm.setForegroundActive(true)
      runCurrent()
      assertEquals("Recovery flag must clear after success", 3, todayCalls.get())
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchesViewModel keeps reconnect recovery pending when today fails and yesterday succeeds then clears on real today recovery`() = runTest {
    val today = MatchDay.today()
    val todayParam = today.toApiDateParam()
    var step = 0
    var nowMs = 10_000L
    val todayCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val step1TodayAttempts = java.util.concurrent.atomic.AtomicInteger(0)
    val expectedStep1TodayAttempts = 1 + com.example.data.remote.LeagueCatalog.trackedLeagues.size
    val step1TodayDone = CompletableDeferred<Unit>()
    val step1YesterdayDone = CompletableDeferred<Unit>()
    val onlineFlow = MutableStateFlow(true)
    val observer = object : ConnectivityObserver {
      override fun isOnline(): Boolean = onlineFlow.value
      override fun observeIsOnline(): Flow<Boolean> = onlineFlow
    }

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        val isToday = dates == todayParam
        if (isToday && league == "all") {
          todayCalls.incrementAndGet()
        }
        return when (step) {
          0 -> {
            if (isToday && league == "all") {
              scoreboardWithEvent(
                eventId = "m_today_partial",
                homeScore = "1",
                awayScore = "0",
                state = "in",
                statusName = "STATUS_FIRST_HALF",
                displayClock = "18'",
              )
            } else {
              EspnScoreboardResponse()
            }
          }
          1 -> {
            if (isToday) {
              if (step1TodayAttempts.incrementAndGet() >= expectedStep1TodayAttempts) {
                step1TodayDone.complete(Unit)
              }
              throw java.io.IOException("today feed down during reconnect")
            } else {
              if (league == "all") {
                step1YesterdayDone.complete(Unit)
              }
              scoreboardWithEvent(
                eventId = "m_yest_live",
                homeScore = "2",
                awayScore = "1",
                state = "in",
                statusName = "STATUS_SECOND_HALF",
                displayClock = "85'",
              )
            }
          }
          else -> {
            if (isToday && league == "all") {
              scoreboardWithEvent(
                eventId = "m_today_partial",
                homeScore = "2",
                awayScore = "0",
                state = "in",
                statusName = "STATUS_FIRST_HALF",
                displayClock = "24'",
              )
            } else if (!isToday) {
              // Secondary yesterday feed failing must not block real today recovery
              throw java.io.IOException("yesterday down during today recovery")
            } else {
              EspnScoreboardResponse()
            }
          }
        }
      }
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null, clock = { nowMs })
    val store = ViewModelStore()
    val vm = MatchesViewModel(repo, createTestPreferencesRepo(backgroundScope), observer)
    store.put("home_partial_recovery_vm", vm)
    try {
      suspend fun awaitHome(label: String, block: suspend () -> Unit) {
        try {
          kotlinx.coroutines.withContext(Dispatchers.Default) {
            kotlinx.coroutines.withTimeout(3_000L) { block() }
          }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
          throw AssertionError("Timed out waiting for: $label (state=${vm.screenState.value.uiState}, calls=${todayCalls.get()})", e)
        }
      }

      awaitHome("initial Success") { vm.screenState.first { it.uiState is MatchesUiState.Success } }
      assertEquals(1, todayCalls.get())

      // Disconnect -> reconnect: today fails completely while yesterday succeeds
      step = 1
      nowMs = 11_000L
      onlineFlow.value = false
      runCurrent()
      onlineFlow.value = true
      advanceTimeBy(360L)
      runCurrent()
      awaitHome("step1TodayDone") { step1TodayDone.await() }
      awaitHome("step1YesterdayDone") { step1YesterdayDone.await() }
      awaitHome("partial attempt settled") {
        while (vm.isReconnectRecoveryInFlight()) {
          kotlinx.coroutines.yield()
        }
      }
      assertEquals(2, todayCalls.get())
      assertTrue("Recovery flag must remain pending when only yesterday succeeded", vm.isReconnectRecoveryPending())
      val cachedTodayMatch = (vm.screenState.value.uiState as MatchesUiState.Success)
        .leagueGroups.flatMap { it.matches }.firstOrNull { it.id == "m_today_partial" }
      assertEquals(1, cachedTodayMatch?.homeTeam?.score)

      // Retry succeeds when today succeeds even while secondary yesterday feed fails
      step = 2
      nowMs = 12_000L
      vm.setForegroundActive(false)
      vm.setForegroundActive(true)
      awaitHome("today recovered score == 2") {
        vm.screenState.first { state ->
          (state.uiState as? MatchesUiState.Success)
            ?.leagueGroups?.flatMap { it.matches }
            ?.firstOrNull { it.id == "m_today_partial" }?.homeTeam?.score == 2
        }
      }
      assertEquals(3, todayCalls.get())
      assertFalse("Recovery flag must clear once today actually recovers", vm.isReconnectRecoveryPending())

      // Subsequent foreground resume within fresh TTL must NOT re-fetch
      nowMs = 13_000L
      vm.setForegroundActive(false)
      vm.setForegroundActive(true)
      runCurrent()
      assertEquals(3, todayCalls.get())
    } finally {
      store.clear()
    }
  }

  @Test
  fun `MatchDetailViewModel cancels connectivity callback on pane ViewModelStore clear and preserves reconnect recovery on reopen`() = runTest {
    val activeSubs = java.util.concurrent.atomic.AtomicInteger(0)
    val maxConcurrentSubs = java.util.concurrent.atomic.AtomicInteger(0)
    val completedCancels = java.util.concurrent.atomic.AtomicInteger(0)
    val onlineFlow = MutableStateFlow(true)
    val trackingObserver = object : ConnectivityObserver {
      override fun isOnline(): Boolean = onlineFlow.value
      override fun observeIsOnline(): Flow<Boolean> = kotlinx.coroutines.flow.callbackFlow {
        val current = activeSubs.incrementAndGet()
        maxConcurrentSubs.accumulateAndGet(current, ::maxOf)
        val forwardJob = launch {
          onlineFlow.collect { trySend(it) }
        }
        awaitClose {
          forwardJob.cancel()
          activeSubs.decrementAndGet()
          completedCancels.incrementAndGet()
        }
      }
    }

    var score = "1"
    var nowMs = 10_000L
    val summaryCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String) =
        retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) =
        retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) =
        retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) =
        retrofit2.Response.success(EspnStandingsResponse())
      override suspend fun getMatchSummary(league: String, eventId: String): retrofit2.Response<EspnMatchSummaryResponse> {
        summaryCalls.incrementAndGet()
        val body = EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = "2026-12-25T18:00Z",
                status = EspnStatusDto(
                  clock = 1800.0,
                  displayClock = "30'",
                  type = EspnStatusTypeDto(state = "in", name = "STATUS_FIRST_HALF"),
                ),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", score = score, team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                  EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "20", displayName = "Chelsea")),
                ),
              ),
            ),
          ),
        )
        val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/summary?event=$eventId"
        val req = okhttp3.Request.Builder().url(url).build()
        val okResp = okhttp3.Response.Builder()
          .request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
          .receivedResponseAtMillis(nowMs)
          .networkResponse(
            okhttp3.Response.Builder().request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
              .receivedResponseAtMillis(nowMs).build(),
          ).build()
        return retrofit2.Response.success(body, okResp)
      }
    }
    val stubApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }
    val repo = FootballRepository(api = stubApi, scores365Api = null, rawApi = rawApi, clock = { nowMs })

    // Parent store simulating MainActivity's ViewModelStore holding MatchesViewModel
    val parentStore = ViewModelStore()
    val matchesVm = MatchesViewModel(repo, createTestPreferencesRepo(backgroundScope), trackingObserver)
    parentStore.put("matches_parent", matchesVm)
    try {
      runCurrent()
      assertEquals("Parent MatchesViewModel registers 1 observer", 1, activeSubs.get())

      // Repeatedly open and close distinct match panes with isolated ViewModelStores
      val matchIds = listOf("ev_h1_1", "ev_h1_2", "ev_h1_3")
      matchIds.forEachIndexed { idx, matchId ->
        val paneStore = ViewModelStore()
        val detailVm = MatchDetailViewModel(repo, "eng.1", matchId, trackingObserver)
        paneStore.put("detail_$matchId", detailVm)
        detailVm.uiState.first { it is MatchDetailUiState.Success }
        assertEquals("Only parent + current pane should be subscribed", 2, activeSubs.get())

        paneStore.clear()
        runCurrent()
        assertEquals("Closing pane must immediately release its connectivity subscription", 1, activeSubs.get())
        assertEquals("Each pane close must cancel its observer", idx + 1, completedCancels.get())
      }
      assertEquals("Subscribers must never accumulate across pane switches", 2, maxConcurrentSubs.get())

      // Reopen first match in a fresh scoped store and verify short offline->online recovery while inactive
      val reopenStore = ViewModelStore()
      val reopenedVm = MatchDetailViewModel(repo, "eng.1", "ev_h1_1", trackingObserver)
      reopenStore.put("detail_ev_h1_1", reopenedVm)
      try {
        reopenedVm.uiState.first { it is MatchDetailUiState.Success }
        val callsBeforeDisconnect = summaryCalls.get()

        reopenedVm.setActiveForAutoRefresh(false)
        onlineFlow.value = false
        runCurrent()
        score = "2"
        nowMs = 12_000L // Within LIVE TTL so recovery MUST depend on pendingReconnectRecovery flag
        onlineFlow.value = true
        advanceTimeBy(400L)
        runCurrent()
        assertEquals("Inactive reopened detail must wait for resume before recovering", callsBeforeDisconnect, summaryCalls.get())

        reopenedVm.setActiveForAutoRefresh(true)
        val recovered = reopenedVm.uiState.first {
          it is MatchDetailUiState.Success && it.data.match.homeTeam.score == 2
        } as MatchDetailUiState.Success
        assertEquals(2, recovered.data.match.homeTeam.score)
      } finally {
        reopenStore.clear()
        runCurrent()
      }
      assertEquals("Parent MatchesViewModel remains alive after pane clears", 1, activeSubs.get())
    } finally {
      parentStore.clear()
      runCurrent()
    }
    assertEquals(0, activeSubs.get())
  }

  @Test
  fun `MatchesViewModel slow-refreshes MatchStatus UNKNOWN every 4 minutes and stops after transitioning to FINISHED`() = runTest {
    val todayParam = MatchDay.today().toApiDateParam()
    var step = 0
    var nowMs = 10_000L
    val todayCalls = java.util.concurrent.atomic.AtomicInteger(0)

    val stubApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/scoreboard?dates=$dates"
        val body = if (dates != todayParam) {
          EspnScoreboardResponse()
        } else {
          todayCalls.incrementAndGet()
          if (step == 0) {
            scoreboardWithEvent("m_unknown_only", "0", "0", "other", "STATUS_TBD_UNKNOWN", "")
          } else {
            scoreboardWithEvent("m_unknown_only", "2", "1", "post", "STATUS_FULL_TIME", "FT")
          }
        }
        val req = okhttp3.Request.Builder().url(url).build()
        val okResp = okhttp3.Response.Builder()
          .request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
          .receivedResponseAtMillis(nowMs)
          .networkResponse(
            okhttp3.Response.Builder().request(req).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
              .receivedResponseAtMillis(nowMs).build(),
          ).build()
        return retrofit2.Response.success(body, okResp)
      }
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) =
        retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getMatchSummary(league: String, eventId: String) =
        retrofit2.Response.success(EspnMatchSummaryResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) =
        retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) =
        retrofit2.Response.success(EspnStandingsResponse())
    }

    val repo = FootballRepository(api = stubApi, scores365Api = null, rawApi = rawApi, clock = { nowMs })
    val store = ViewModelStore()
    val vm = MatchesViewModel(repo, createTestPreferencesRepo(backgroundScope))
    store.put("l1_unknown_vm", vm)
    try {
      val initial = vm.screenState.first { it.uiState is MatchesUiState.Success }
      val initialMatch = (initial.uiState as MatchesUiState.Success).leagueGroups.flatMap { it.matches }.single()
      assertEquals(MatchStatus.UNKNOWN, initialMatch.status)
      assertEquals(1, todayCalls.get())

      // Must NOT fast-poll at 65s for UNKNOWN
      nowMs = 75_000L
      advanceTimeBy(65_000L)
      runCurrent()
      assertEquals("UNKNOWN match must not trigger 45s/60s fast polling", 1, todayCalls.get())

      // Advance to complete the 4-minute slow recheck interval and transition to FINISHED
      step = 1
      nowMs = 260_000L
      advanceTimeBy(180_000L)
      val finished = vm.screenState.first { state ->
        (state.uiState as? MatchesUiState.Success)
          ?.leagueGroups?.flatMap { it.matches }
          ?.firstOrNull()?.status == MatchStatus.FINISHED
      }
      val finishedMatch = (finished.uiState as MatchesUiState.Success).leagueGroups.flatMap { it.matches }.single()
      assertEquals(MatchStatus.FINISHED, finishedMatch.status)
      assertEquals(2, finishedMatch.homeTeam.score)
      val callsAfterFinish = todayCalls.get()
      assertEquals(2, callsAfterFinish)

      // Once FINISHED, slow polling must stop completely
      nowMs = 600_000L
      advanceTimeBy(300_000L)
      runCurrent()
      assertEquals("Polling must stop after UNKNOWN match becomes FINISHED", callsAfterFinish, todayCalls.get())
    } finally {
      store.clear()
    }
  }

  @Test
  fun testLaunchWarmUpRethrowsCancellationExceptionAndDoesNotWarmUp() = runTest {
    val tomorrowParam = MatchDay.today().plusDays(1).toApiDateParam()
    val warmUpCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val stubApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        if (dates == tomorrowParam) {
          warmUpCalls.incrementAndGet()
        }
        return EspnScoreboardResponse()
      }

      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) =
        EspnScoreboardResponse()

      override suspend fun getMatchSummary(league: String, eventId: String) =
        EspnMatchSummaryResponse()

      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) =
        EspnTeamScheduleResponse()

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse {
        warmUpCalls.incrementAndGet()
        return EspnStandingsResponse()
      }
    }

    val prefReadCount = java.util.concurrent.atomic.AtomicInteger(0)
    val cancellingDataStore = object : androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> {
      override val data: Flow<androidx.datastore.preferences.core.Preferences> =
        kotlinx.coroutines.flow.flow {
          prefReadCount.incrementAndGet()
          throw kotlinx.coroutines.CancellationException("simulated cancellation while reading prefs")
        }

      override suspend fun updateData(
        transform: suspend (t: androidx.datastore.preferences.core.Preferences) -> androidx.datastore.preferences.core.Preferences,
      ): androidx.datastore.preferences.core.Preferences =
        throw UnsupportedOperationException("not used")
    }

    val repo = FootballRepository(api = stubApi, scores365Api = null, enableLaunchCacheWarming = true)
    val store = ViewModelStore()
    val vm = MatchesViewModel(repo, UserPreferencesRepository(cancellingDataStore))
    store.put("cancel_warmup_vm", vm)
    try {
      runCurrent()
      assertTrue("prefFlows.first() must have been attempted", prefReadCount.get() >= 1)
      // warmUpCacheOnLaunch uses Dispatchers.IO + delay(450L); wait real time to prove it was never invoked.
      kotlinx.coroutines.withContext(Dispatchers.Default) {
        kotlinx.coroutines.delay(750L)
      }
      assertEquals(
        "CancellationException during prefFlows.first() must prevent warmUpCacheOnLaunch from running",
        0,
        warmUpCalls.get(),
      )
    } finally {
      store.clear()
    }
  }

  @Test
  fun testLaunchWarmUpFallsBackOnRealPreferenceException() = runTest {
    val tomorrowParam = MatchDay.today().plusDays(1).toApiDateParam()
    val warmUpTriggered = CompletableDeferred<Unit>()
    val stubApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        if (dates == tomorrowParam) {
          warmUpTriggered.complete(Unit)
        }
        return EspnScoreboardResponse()
      }

      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) =
        EspnScoreboardResponse()

      override suspend fun getMatchSummary(league: String, eventId: String) =
        EspnMatchSummaryResponse()

      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) =
        EspnTeamScheduleResponse()

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse {
        warmUpTriggered.complete(Unit)
        return EspnStandingsResponse()
      }
    }

    val failingDataStore = object : androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> {
      override val data: Flow<androidx.datastore.preferences.core.Preferences> =
        kotlinx.coroutines.flow.flow {
          throw IOException("simulated disk failure")
        }

      override suspend fun updateData(
        transform: suspend (t: androidx.datastore.preferences.core.Preferences) -> androidx.datastore.preferences.core.Preferences,
      ): androidx.datastore.preferences.core.Preferences =
        throw UnsupportedOperationException("not used")
    }

    val repo = FootballRepository(api = stubApi, scores365Api = null, enableLaunchCacheWarming = true)
    val store = ViewModelStore()
    val vm = MatchesViewModel(repo, UserPreferencesRepository(failingDataStore))
    store.put("fallback_warmup_vm", vm)
    try {
      runCurrent()
      val reached = kotlinx.coroutines.withContext(Dispatchers.Default) {
        kotlinx.coroutines.withTimeoutOrNull(3_000L) {
          warmUpTriggered.await()
          true
        }
      } ?: false
      assertTrue(
        "Non-cancellation IOException must fall back to default leagues and still run warmUpCacheOnLaunch",
        reached,
      )
    } finally {
      store.clear()
    }
  }
}

