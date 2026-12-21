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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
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
      assertTrue(vm.screenState.value.isRefreshing)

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
}
