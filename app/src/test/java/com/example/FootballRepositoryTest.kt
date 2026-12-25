package com.example

import com.example.data.remote.EspnAddressDto
import com.example.data.remote.EspnAthleteDto
import com.example.data.remote.EspnBoxscoreDto
import com.example.data.remote.EspnBoxscoreTeamDto
import com.example.data.remote.EspnBroadcastDto
import com.example.data.remote.EspnBroadcastMediaDto
import com.example.data.remote.EspnClockDto
import com.example.data.remote.EspnCompetitionDto
import com.example.data.remote.EspnCompetitorDto
import com.example.data.remote.EspnDetailDto
import com.example.data.remote.EspnDetailTypeDto
import com.example.data.remote.EspnEventDto
import com.example.data.remote.EspnGameInfoDto
import com.example.data.remote.EspnInjuryAthleteDto
import com.example.data.remote.EspnInjuryDetailsDto
import com.example.data.remote.EspnInjuryItemDto
import com.example.data.remote.EspnInjuryTypeDto
import com.example.data.remote.EspnKeyEventDto
import com.example.data.remote.EspnLeagueDto
import com.example.data.remote.EspnLeagueSeasonDto
import com.example.data.remote.EspnMatchSummaryResponse
import com.example.data.remote.EspnOfficialDto
import com.example.data.remote.EspnOfficialPositionDto
import com.example.data.remote.EspnParticipantDto
import com.example.data.remote.EspnPastGameDto
import com.example.data.remote.EspnPeriodDto
import com.example.data.remote.EspnPlayerStatDto
import com.example.data.remote.EspnPositionDto
import com.example.data.remote.EspnRecordDto
import com.example.data.remote.EspnRosterDto
import com.example.data.remote.EspnRosterEntryDto
import com.example.data.remote.EspnRosterPlayDto
import com.example.data.remote.EspnScheduleScoreDto
import com.example.data.remote.EspnScoreboardResponse
import com.example.data.remote.EspnSoccerApi
import com.example.data.remote.EspnStandingsChildDto
import com.example.data.remote.EspnStandingsEntryDto
import com.example.data.remote.EspnStandingsNoteDto
import com.example.data.remote.EspnStandingsResponse
import com.example.data.remote.EspnStandingsStatDto
import com.example.data.remote.EspnStandingsTableDto
import com.example.data.remote.EspnStatDto
import com.example.data.remote.EspnStatusDto
import com.example.data.remote.EspnStatusTypeDto
import com.example.data.remote.EspnSummaryHeaderDto
import com.example.data.remote.EspnTeamDto
import com.example.data.remote.EspnTeamInjuriesDto
import com.example.data.remote.EspnTeamLastFiveDto
import com.example.data.remote.EspnTeamRefDto
import com.example.data.remote.EspnTeamScheduleCompetitionDto
import com.example.data.remote.EspnTeamScheduleCompetitorDto
import com.example.data.remote.EspnTeamScheduleEventDto
import com.example.data.remote.EspnTeamScheduleHeaderDto
import com.example.data.remote.EspnTeamScheduleResponse
import com.example.data.remote.EspnVenueDto
import com.example.data.remote.EspnWeekDto
import com.example.data.remote.FetchSource
import com.example.data.remote.ResponseMeta
import com.example.domain.model.MatchDetailData
import com.example.domain.model.MatchItem
import com.example.domain.model.TeamInfo
import com.example.domain.model.formatLiveClockWithSeconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.yield
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import com.example.data.remote.Scores365AbsenceDetailDto
import com.example.data.remote.Scores365AllScoresResponse
import com.example.data.remote.Scores365Api
import com.example.data.remote.Scores365CompetitionDto
import com.example.data.remote.Scores365CompetitionsResponse
import com.example.data.remote.Scores365CompetitorDto
import com.example.data.remote.Scores365GameDetailDto
import com.example.data.remote.Scores365GameDetailResponse
import com.example.data.remote.Scores365GameSummaryDto
import com.example.data.remote.Scores365LineupMemberDto
import com.example.data.remote.Scores365LineupsDto
import com.example.data.remote.Scores365PositionDto
import com.example.data.remote.Scores365RootMemberDto
import com.example.data.remote.ArabicFootballTranslator
import com.example.data.remote.EspnLinkDto
import com.example.data.remote.EspnSeasonDto
import com.example.data.remote.LeagueCatalog
import com.example.data.remote.NetworkModule
import com.example.data.repository.FootballRepository
import com.example.domain.model.AbsenceReasonType
import com.example.domain.model.LineupStatus
import com.example.domain.model.MatchDay
import com.example.domain.model.MatchEvent
import com.example.domain.model.MatchEventType
import com.example.domain.model.MatchLineupPlayer
import com.example.domain.model.MatchStatItem
import com.example.domain.model.MatchStatus
import com.example.domain.model.computeHalfTimeSummary
import com.example.domain.model.isHighlightEvent
import com.example.domain.model.partitionMatchStats
import com.example.ui.components.buildLeagueLogoAttemptUrls
import com.example.ui.components.formatPitchPlayerName
import com.example.ui.components.organizePlayersIntoLines
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class FootballRepositoryTest {

  private class FakeEspnSoccerApi : EspnSoccerApi {
    override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
      if (league != "esp.1") {
        return EspnScoreboardResponse(leagues = emptyList(), events = emptyList())
      }
      return EspnScoreboardResponse(
        leagues = listOf(EspnLeagueDto(id = "esp.1", name = "LaLiga", slug = "esp.1")),
        events = listOf(
          EspnEventDto(
            id = "m_live",
            date = "2026-11-29T18:00Z",
            competitions = listOf(
              EspnCompetitionDto(
                id = "m_live",
                status = EspnStatusDto(
                  displayClock = "64'",
                  type = EspnStatusTypeDto(state = "in", completed = false),
                ),
                competitors = listOf(
                  EspnCompetitorDto(
                    homeAway = "home",
                    score = "2",
                    team = EspnTeamDto(id = "1", displayName = "Real Madrid", abbreviation = "RMA"),
                  ),
                  EspnCompetitorDto(
                    homeAway = "away",
                    score = "1",
                    team = EspnTeamDto(id = "2", displayName = "Barcelona", abbreviation = "BAR"),
                  ),
                ),
              ),
            ),
          ),
          EspnEventDto(
            id = "m_finished",
            date = "2026-11-29T13:00Z",
            competitions = listOf(
              EspnCompetitionDto(
                id = "m_finished",
                status = EspnStatusDto(
                  displayClock = "FT",
                  type = EspnStatusTypeDto(state = "post", completed = true),
                ),
                competitors = listOf(
                  EspnCompetitorDto(
                    homeAway = "home",
                    score = "3",
                    winner = true,
                    team = EspnTeamDto(id = "3", displayName = "Sevilla", abbreviation = "SEV"),
                  ),
                  EspnCompetitorDto(
                    homeAway = "away",
                    score = "0",
                    winner = false,
                    team = EspnTeamDto(id = "4", displayName = "Real Betis", abbreviation = "BET"),
                  ),
                ),
              ),
            ),
          ),
          EspnEventDto(
            id = "m_upcoming",
            date = "2026-11-29T20:00Z",
            competitions = listOf(
              EspnCompetitionDto(
                id = "m_upcoming",
                status = EspnStatusDto(
                  type = EspnStatusTypeDto(state = "pre", completed = false),
                ),
                competitors = listOf(
                  EspnCompetitorDto(
                    homeAway = "home",
                    score = "0",
                    team = EspnTeamDto(id = "5", displayName = "Villarreal", abbreviation = "VIL"),
                  ),
                  EspnCompetitorDto(
                    homeAway = "away",
                    score = "0",
                    team = EspnTeamDto(id = "6", displayName = "Real Sociedad", abbreviation = "RSO"),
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
      return EspnMatchSummaryResponse()
    }

    override suspend fun getTeamSchedule(
      league: String,
      teamId: String,
      fixture: Boolean?,
    ): EspnTeamScheduleResponse = EspnTeamScheduleResponse()

    override suspend fun getLeagueStandings(league: String): EspnStandingsResponse =
      EspnStandingsResponse()
  }

  @Test
  fun `parses live, upcoming, and finished matches in priority order`() = runTest {
    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null)
    val day = MatchDay(2026, 11, 29)
    val result = repo.getMatchesForDate(day)

    assertTrue(result.isSuccess)
    val matches = result.getOrThrow()
    assertEquals(3, matches.size)
    assertEquals(MatchStatus.LIVE, matches[0].status)
    assertEquals("ريال مدريد", matches[0].homeTeam.arabicName)
    assertEquals("https://a.espncdn.com/i/teamlogos/soccer/500/1.png", matches[0].homeTeam.logoUrl)
    assertEquals("https://a.espncdn.com/i/leaguelogos/soccer/500/15.png", matches[0].leagueLogoUrl)
    assertEquals(2, matches[0].homeTeam.score)
    assertEquals(MatchStatus.UPCOMING, matches[1].status)
    assertEquals("11:00 مساءً", matches[1].kickoffTimeFormatted)
    assertEquals(null, matches[1].homeTeam.score)
    assertEquals(MatchStatus.FINISHED, matches[2].status)
    assertEquals(3, matches[2].homeTeam.score)
  }

  @Test
  fun `translates both mapped and unmapped teams and leagues to Arabic`() {
    assertEquals("أرسنال", com.example.data.remote.ArabicFootballTranslator.translateTeamName("Arsenal", "Arsenal"))
    assertEquals("الخلود", com.example.data.remote.ArabicFootballTranslator.translateTeamName("Al-Kholood", null))

    val unmappedTeam = com.example.data.remote.ArabicFootballTranslator.translateTeamName("Wolverhampton FC", null)
    assertTrue(unmappedTeam.any { it in '\u0600'..'\u06FF' })
    assertTrue(unmappedTeam.none { it in 'a'..'z' || it in 'A'..'Z' })

    val dynamicClub = com.example.data.remote.ArabicFootballTranslator.translateTeamName("Al-Najma SC", null)
    assertTrue(dynamicClub.any { it in '\u0600'..'\u06FF' })
    assertTrue(dynamicClub.none { it in 'a'..'z' || it in 'A'..'Z' })

    val unmappedLeague = com.example.data.remote.LeagueCatalog.arabicLeagueName("custom.cup", "Arab Super Cup")
    assertTrue(unmappedLeague.any { it in '\u0600'..'\u06FF' })
    assertTrue(unmappedLeague.none { it in 'a'..'z' || it in 'A'..'Z' })
  }

  @Test
  fun `computes performance metrics accurately from match detail stats`() {
    val match = com.example.domain.model.MatchItem(
      id = "m1",
      leagueSlug = "esp.1",
      leagueName = "LaLiga",
      leagueArabicName = "الدوري الإسباني",
      leagueLogoUrl = null,
      dateIso = "2026-11-29T18:00Z",
      epochMillis = 0L,
      kickoffTimeFormatted = "20:00",
      status = MatchStatus.FINISHED,
      statusCode = "STATUS_FULL_TIME",
      minuteDisplay = "انتهت",
      venueName = null,
      venueCity = null,
      homeTeam = com.example.domain.model.TeamInfo(
        id = "1",
        name = "Real Madrid",
        arabicName = "ريال مدريد",
        abbreviation = "RMA",
        logoUrl = null,
        score = 2,
        isWinner = true,
        record = null,
      ),
      awayTeam = com.example.domain.model.TeamInfo(
        id = "2",
        name = "Barcelona",
        arabicName = "برشلونة",
        abbreviation = "BAR",
        logoUrl = null,
        score = 1,
        isWinner = false,
        record = null,
      ),
    )
    val detail = com.example.domain.model.MatchDetailData(
      match = match,
      stats = listOf(
        com.example.domain.model.MatchStatItem("الاستحواذ", "60%", "40%", 0.6f, key = "possessionPct"),
        com.example.domain.model.MatchStatItem("إجمالي التسديدات", "15", "10", 0.6f, key = "totalShots"),
        com.example.domain.model.MatchStatItem("على المرمى", "6", "3", 0.67f, key = "shotsOnTarget"),
        com.example.domain.model.MatchStatItem("الركنيات", "7", "2", 0.78f, key = "wonCorners"),
      ),
      events = emptyList(),
      homeLineup = emptyList(),
      awayLineup = emptyList(),
      formationHome = "4-3-3",
      formationAway = "4-2-3-1",
      attendance = null,
    )

    val metrics = com.example.domain.model.MatchPerformanceMetrics.fromDetail(detail)!!
    assertEquals(60f, metrics.homePossessionPct, 0.1f)
    assertEquals(40f, metrics.awayPossessionPct, 0.1f)
    assertEquals(40, metrics.homeShotAccuracyPct)
    assertEquals(30, metrics.awayShotAccuracyPct)
    assertTrue(metrics.homeDominanceShare > 0.55f)
    assertTrue(metrics.homeRating > metrics.awayRating)
  }

  @Test
  fun `builds lightweight combiner mirror first and direct fallback logo attempt urls`() {
    com.example.ui.components.LogoCdnRouter.resetForTesting()
    val clubAttempts = com.example.ui.components.buildLogoAttemptUrls(
      logoUrl = "https://a.espncdn.com/i/teamlogos/soccer/500/364.png",
      teamId = "364",
      targetPx = 128,
    )
    assertEquals(
      listOf(
        "https://a1.espncdn.com/combiner/i?img=/i/teamlogos/soccer/500/364.png&w=128&h=128&transparent=true",
        "https://a.espncdn.com/combiner/i?img=/i/teamlogos/soccer/500/364.png&w=128&h=128&transparent=true",
        "https://a1.espncdn.com/i/teamlogos/soccer/500/364.png",
        "https://a.espncdn.com/i/teamlogos/soccer/500/364.png",
      ),
      clubAttempts,
    )

    val countryAttempts = com.example.ui.components.buildLogoAttemptUrls(
      logoUrl = "http://a.espncdn.com/i/teamlogos/countries/500/nzl.png",
      teamId = "4153",
      targetPx = 128,
    )
    assertEquals(
      "https://a1.espncdn.com/combiner/i?img=/i/teamlogos/countries/500/nzl.png&w=128&h=128&transparent=true",
      countryAttempts[0],
    )
    assertEquals(
      "https://a.espncdn.com/combiner/i?img=/i/teamlogos/countries/500/nzl.png&w=128&h=128&transparent=true",
      countryAttempts[1],
    )
    assertEquals("https://a1.espncdn.com/i/teamlogos/countries/500/nzl.png", countryAttempts[2])
    assertEquals("https://a.espncdn.com/i/teamlogos/countries/500/nzl.png", countryAttempts[3])
    assertTrue(countryAttempts.size >= 4)

    val protocolRelative = com.example.ui.components.buildLogoAttemptUrls(
      logoUrl = "//a.espncdn.com/i/teamlogos/soccer/500/929.png",
      teamId = "929",
      targetPx = 192,
    )
    assertEquals(
      "https://a1.espncdn.com/combiner/i?img=/i/teamlogos/soccer/500/929.png&w=192&h=192&transparent=true",
      protocolRelative.first(),
    )
    assertTrue(protocolRelative.contains("https://a1.espncdn.com/i/teamlogos/soccer/500/929.png"))
    assertTrue(protocolRelative.contains("https://a.espncdn.com/i/teamlogos/soccer/500/929.png"))

    val idOnlyAttempts = com.example.ui.components.buildLogoAttemptUrls(
      logoUrl = null,
      teamId = "367",
      targetPx = 128,
    )
    assertEquals(
      listOf(
        "https://a1.espncdn.com/combiner/i?img=/i/teamlogos/soccer/500/367.png&w=128&h=128&transparent=true",
        "https://a.espncdn.com/combiner/i?img=/i/teamlogos/soccer/500/367.png&w=128&h=128&transparent=true",
        "https://a1.espncdn.com/i/teamlogos/soccer/500/367.png",
        "https://a.espncdn.com/i/teamlogos/soccer/500/367.png",
      ),
      idOnlyAttempts,
    )

    val v6First = java.net.InetAddress.getByAddress(
      "a.espncdn.com",
      byteArrayOf(0x2a, 0x02, 0x26, 0xf0.toByte(), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1),
    )
    val v4First = java.net.InetAddress.getByAddress(
      "a.espncdn.com",
      byteArrayOf(2, 19, 252.toByte(), 197.toByte()),
    )
    val sorted = com.example.ui.components.Ipv4PreferredDns.sortIpv4First(listOf(v6First, v4First))
    assertEquals(listOf(v4First, v6First), sorted)

    assertEquals(
      "ريال زاراغوزا",
      com.example.data.remote.ArabicFootballTranslator.translateTeamName("Real Zaragoza", null),
    )

    val nov30 = MatchDay(2026, 11, 30)
    val dec1 = MatchDay(2026, 12, 1)
    assertEquals(1, nov30.daysUntil(dec1))
    assertEquals(-1, dec1.daysUntil(nov30))
    assertEquals(0, nov30.daysUntil(nov30))
    assertEquals(dec1, nov30.plusDays(1))
  }

  @Test
  fun `formats morning Makkah time, sorts events descending, and parses prematch stats and details`() = runTest {
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        if (league != "eng.1") return EspnScoreboardResponse()
        return EspnScoreboardResponse(
          leagues = listOf(EspnLeagueDto(id = "eng.1", name = "Premier League", slug = "eng.1")),
          events = listOf(
            EspnEventDto(
              id = "m_am",
              date = "2026-11-29T06:30Z",
              competitions = listOf(
                EspnCompetitionDto(
                  id = "m_am",
                  status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                  details = listOf(
                    EspnDetailDto(
                      clock = EspnClockDto("12'"),
                      scoringPlay = true,
                      team = EspnTeamRefDto("10"),
                      athletesInvolved = listOf(EspnAthleteDto(displayName = "Saka")),
                    ),
                    EspnDetailDto(
                      clock = EspnClockDto("45+2'"),
                      yellowCard = true,
                      team = EspnTeamRefDto("20"),
                      athletesInvolved = listOf(EspnAthleteDto(displayName = "Rodri")),
                    ),
                    EspnDetailDto(
                      clock = EspnClockDto("90+3'"),
                      scoringPlay = true,
                      team = EspnTeamRefDto("10"),
                      athletesInvolved = listOf(EspnAthleteDto(displayName = "Rice")),
                    ),
                  ),
                  competitors = listOf(
                    EspnCompetitorDto(
                      homeAway = "home",
                      team = EspnTeamDto(id = "10", displayName = "Arsenal", abbreviation = "ARS"),
                    ),
                    EspnCompetitorDto(
                      homeAway = "away",
                      team = EspnTeamDto(id = "20", displayName = "Manchester City", abbreviation = "MCI"),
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
        return EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
            week = EspnWeekDto(number = 14, text = "Matchweek 14"),
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = "2026-11-29T06:30Z",
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                competitors = listOf(
                  EspnCompetitorDto(
                    homeAway = "home",
                    form = "WWDWW",
                    team = EspnTeamDto(id = "10", displayName = "Arsenal", abbreviation = "ARS"),
                    record = listOf(EspnRecordDto(type = "points", displayValue = "33")),
                  ),
                  EspnCompetitorDto(
                    homeAway = "away",
                    form = "LDWWW",
                    team = EspnTeamDto(id = "20", displayName = "Manchester City", abbreviation = "MCI"),
                    record = listOf(EspnRecordDto(type = "points", displayValue = "27")),
                  ),
                ),
              ),
            ),
          ),
          boxscore = EspnBoxscoreDto(
            teams = listOf(
              EspnBoxscoreTeamDto(
                team = EspnTeamDto(id = "10"),
                statistics = listOf(
                  EspnStatDto(name = "totalGoals", displayValue = "28", label = "Goals"),
                  EspnStatDto(name = "goalDifference", displayValue = "14", label = "Goal Difference"),
                ),
              ),
              EspnBoxscoreTeamDto(
                team = EspnTeamDto(id = "20"),
                statistics = listOf(
                  EspnStatDto(name = "totalGoals", displayValue = "22", label = "Goals"),
                  EspnStatDto(name = "goalDifference", displayValue = "-2", label = "Goal Difference"),
                ),
              ),
            ),
          ),
          keyEvents = listOf(
            EspnKeyEventDto(
              id = "e1",
              clock = EspnClockDto("15'"),
              scoringPlay = true,
              type = EspnDetailTypeDto(text = "Goal"),
              team = EspnTeamRefDto("10"),
              participants = listOf(EspnParticipantDto(EspnAthleteDto(displayName = "Saka"))),
            ),
            EspnKeyEventDto(
              id = "e2",
              clock = EspnClockDto("90+1'"),
              type = EspnDetailTypeDto(text = "Yellow Card"),
              team = EspnTeamRefDto("20"),
              participants = listOf(EspnParticipantDto(EspnAthleteDto(displayName = "Rodri"))),
            ),
            EspnKeyEventDto(
              id = "e3",
              clock = EspnClockDto("45+2'"),
              scoringPlay = true,
              type = EspnDetailTypeDto(text = "Goal"),
              team = EspnTeamRefDto("20"),
              participants = listOf(EspnParticipantDto(EspnAthleteDto(displayName = "Haaland"))),
            ),
          ),
          gameInfo = EspnGameInfoDto(
            venue = EspnVenueDto(fullName = "Emirates Stadium", address = EspnAddressDto(city = "London")),
            attendance = 60250,
            officials = listOf(
              EspnOfficialDto(
                fullName = "Michael Oliver",
                position = EspnOfficialPositionDto(name = "Referee"),
              ),
            ),
            commentator = "Issam Chawali",
          ),
          broadcasts = listOf(
            EspnBroadcastDto(media = EspnBroadcastMediaDto(shortName = "beIN Sports 1")),
          ),
          lastFiveGames = listOf(
            EspnTeamLastFiveDto(
              team = EspnTeamDto(id = "10"),
              events = listOf(
                EspnPastGameDto(
                  id = "p1",
                  gameDate = "2026-11-22T15:00Z",
                  score = "2-0",
                  gameResult = "W",
                  atVs = "vs",
                  opponent = EspnTeamDto(id = "3", displayName = "Chelsea"),
                ),
              ),
            ),
          ),
        )
      }

      override suspend fun getTeamSchedule(
        league: String,
        teamId: String,
        fixture: Boolean?,
      ): EspnTeamScheduleResponse = EspnTeamScheduleResponse()

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse =
        EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val matches = repo.getMatchesForDate(MatchDay(2026, 11, 29)).getOrThrow()
    assertEquals(1, matches.size)
    assertEquals("9:30 صباحاً", matches[0].kickoffTimeFormatted)
    assertEquals(listOf("90+3'", "45+2'", "12'"), matches[0].keyEvents.map { it.clock })

    val detail = repo.getMatchDetail("eng.1", "m_am").getOrThrow()
    assertEquals(listOf("90+1'", "45+2'", "15'"), detail.events.map { it.clock })
    assertEquals("الجولة 14", detail.roundLabel)
    assertEquals("60,250", detail.attendance)
    assertTrue(!detail.refereeName.isNullOrBlank())
    assertTrue(!detail.commentatorName.isNullOrBlank())
    assertEquals(listOf("beIN Sports 1"), detail.broadcasters)
    assertEquals("WWDWW", detail.homeFormString)
    assertEquals("LDWWW", detail.awayFormString)
    assertEquals(1, detail.homeRecentGames.size)
    assertTrue(detail.stats.any { it.key == "points" && it.homeValue == "33" && it.awayValue == "27" })
    val gdStat = detail.stats.first { it.key == "goalDifference" }
    assertTrue(gdStat.homeRatio in 0f..1f && gdStat.homeRatio > 0.5f)
  }

  @Test
  fun `parses absent injured suspended and red carded players per team`() = runTest {
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()

      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ): EspnScoreboardResponse = EspnScoreboardResponse()

      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        return EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = "2026-11-29T18:00Z",
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "in", completed = false)),
                competitors = listOf(
                  EspnCompetitorDto(
                    homeAway = "home",
                    team = EspnTeamDto(id = "10", displayName = "Arsenal", abbreviation = "ARS"),
                  ),
                  EspnCompetitorDto(
                    homeAway = "away",
                    team = EspnTeamDto(id = "20", displayName = "Manchester City", abbreviation = "MCI"),
                  ),
                ),
              ),
            ),
          ),
          rosters = listOf(
            EspnRosterDto(
              homeAway = "home",
              formation = "4-3-3",
              team = EspnTeamDto(id = "10"),
              roster = listOf(
                EspnRosterEntryDto(
                  active = true,
                  starter = true,
                  jersey = "1",
                  position = EspnPositionDto(abbreviation = "GK"),
                  athlete = EspnAthleteDto(displayName = "David Raya"),
                ),
                EspnRosterEntryDto(
                  active = true,
                  starter = true,
                  jersey = "2",
                  position = EspnPositionDto(abbreviation = "D"),
                  athlete = EspnAthleteDto(displayName = "William Saliba"),
                  plays = listOf(EspnRosterPlayDto(clock = EspnClockDto("67'"), redCard = true)),
                  stats = listOf(EspnPlayerStatDto(name = "redCards", value = 1.0)),
                ),
                EspnRosterEntryDto(
                  active = false,
                  starter = false,
                  reason = "Suspended",
                  jersey = "8",
                  position = EspnPositionDto(abbreviation = "M"),
                  athlete = EspnAthleteDto(displayName = "Martin Odegaard"),
                ),
              ),
            ),
            EspnRosterDto(
              homeAway = "away",
              formation = "4-2-3-1",
              team = EspnTeamDto(id = "20"),
              roster = listOf(
                EspnRosterEntryDto(
                  active = true,
                  starter = true,
                  jersey = "31",
                  position = EspnPositionDto(abbreviation = "GK"),
                  athlete = EspnAthleteDto(displayName = "Ederson"),
                ),
              ),
            ),
          ),
          keyEvents = listOf(
            EspnKeyEventDto(
              id = "rc_away",
              clock = EspnClockDto("82'"),
              type = EspnDetailTypeDto(text = "Red Card"),
              team = EspnTeamRefDto("20"),
              participants = listOf(EspnParticipantDto(EspnAthleteDto(displayName = "Rodri"))),
            ),
          ),
          injuries = listOf(
            EspnTeamInjuriesDto(
              team = EspnTeamDto(id = "10"),
              injuries = listOf(
                EspnInjuryItemDto(
                  status = "Out",
                  details = EspnInjuryDetailsDto(type = "Knee"),
                  athlete = EspnInjuryAthleteDto(
                    displayName = "Gabriel Jesus",
                    jersey = "9",
                    position = EspnPositionDto(abbreviation = "F"),
                  ),
                ),
              ),
            ),
            EspnTeamInjuriesDto(
              team = EspnTeamDto(id = "20"),
              injuries = listOf(
                EspnInjuryItemDto(
                  status = "Out",
                  type = EspnInjuryTypeDto(description = "Hamstring"),
                  athlete = EspnInjuryAthleteDto(
                    displayName = "Kevin De Bruyne",
                    jersey = "17",
                    position = EspnPositionDto(abbreviation = "M"),
                  ),
                ),
              ),
            ),
          ),
        )
      }

      override suspend fun getTeamSchedule(
        league: String,
        teamId: String,
        fixture: Boolean?,
      ): EspnTeamScheduleResponse = EspnTeamScheduleResponse()

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse =
        EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val detail = repo.getMatchDetail("eng.1", "m_absent").getOrThrow()

    // Active lineup excludes active=false player (Odegaard)
    assertEquals(2, detail.homeLineup.size)

    // Home absents: Jesus (Knee injury), Saliba (Red card 67'), Odegaard (Suspended)
    assertEquals(3, detail.homeAbsent.size)
    assertTrue(detail.homeAbsent.any { it.reasonType == AbsenceReasonType.INJURY && it.reasonLabel.contains("الركبة") })
    assertTrue(detail.homeAbsent.any { it.reasonType == AbsenceReasonType.RED_CARD && it.reasonLabel == "طرد (67')" })
    assertTrue(detail.homeAbsent.any { it.reasonType == AbsenceReasonType.SUSPENSION && it.reasonLabel == "إيقاف" })

    // Away absents: De Bruyne (Hamstring injury) + Rodri (Red card 82' from keyEvents)
    assertEquals(2, detail.awayAbsent.size)
    assertTrue(detail.awayAbsent.any { it.reasonType == AbsenceReasonType.INJURY && it.reasonLabel.contains("أوتار الركبة") })
    assertTrue(detail.awayAbsent.any { it.reasonType == AbsenceReasonType.RED_CARD && it.reasonLabel == "طرد (82')" })
  }

  @Test
  fun `fetches and deduplicates full league season schedule across calendar months`() = runTest {
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()

      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ): EspnScoreboardResponse {
        val leagueDto = EspnLeagueDto(
          id = "23",
          name = "Premier League",
          slug = "eng.1",
          season = EspnLeagueSeasonDto(
            year = 2026,
            startDate = "2026-08-01T00:00Z",
            endDate = "2027-05-31T23:59Z",
            displayName = "2026-27 English Premier League",
          ),
          calendar = listOf("2026-08-15T12:00Z", "2027-01-10T15:00Z"),
        )
        return when (dates) {
          null -> EspnScoreboardResponse(leagues = listOf(leagueDto), events = emptyList())
          "202608" -> EspnScoreboardResponse(
            leagues = listOf(leagueDto),
            events = listOf(
              EspnEventDto(
                id = "s_aug",
                date = "2026-08-15T14:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "s_aug",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "post", completed = true)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", score = "2", winner = true, team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                      EspnCompetitorDto(homeAway = "away", score = "0", winner = false, team = EspnTeamDto(id = "20", displayName = "Chelsea")),
                    ),
                  ),
                ),
              ),
            ),
          )
          "202701" -> EspnScoreboardResponse(
            leagues = listOf(leagueDto),
            events = listOf(
              EspnEventDto(
                id = "s_jan",
                date = "2027-01-10T16:30Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "s_jan",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "20", displayName = "Chelsea")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "10", displayName = "Arsenal")),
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

      override suspend fun getTeamSchedule(
        league: String,
        teamId: String,
        fixture: Boolean?,
      ): EspnTeamScheduleResponse = EspnTeamScheduleResponse()

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse =
        EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val schedule = repo.getLeagueSeasonMatches("eng.1").getOrThrow()
    assertEquals("الدوري الإنجليزي الممتاز", schedule.leagueArabicName)
    assertEquals(2, schedule.matches.size)
    assertEquals("s_aug", schedule.matches[0].id)
    assertEquals("s_jan", schedule.matches[1].id)
  }

  @Test
  fun `splits events across halves using period and computes first half score`() = runTest {
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        return EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = "2026-11-29T18:00Z",
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "post", completed = true)),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", score = "2", team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                  EspnCompetitorDto(homeAway = "away", score = "2", team = EspnTeamDto(id = "20", displayName = "Liverpool")),
                ),
              ),
            ),
          ),
          keyEvents = listOf(
            EspnKeyEventDto(
              id = "g1",
              clock = EspnClockDto("14'"),
              period = EspnPeriodDto(1),
              scoringPlay = true,
              type = EspnDetailTypeDto(text = "Goal"),
              team = EspnTeamRefDto("10"),
              participants = listOf(EspnParticipantDto(EspnAthleteDto(displayName = "Saka"))),
            ),
            EspnKeyEventDto(
              id = "g2",
              clock = EspnClockDto("45+6'"),
              period = EspnPeriodDto(1),
              scoringPlay = true,
              type = EspnDetailTypeDto(text = "Goal"),
              team = EspnTeamRefDto("20"),
              participants = listOf(EspnParticipantDto(EspnAthleteDto(displayName = "Salah"))),
            ),
            EspnKeyEventDto(
              id = "g3",
              clock = EspnClockDto("45+1'"),
              period = EspnPeriodDto(2), // extra-long edge test: period=2 precedes period=1 even with lower minute string
              scoringPlay = true,
              type = EspnDetailTypeDto(text = "Goal"),
              team = EspnTeamRefDto("10"),
              participants = listOf(EspnParticipantDto(EspnAthleteDto(displayName = "Havertz"))),
            ),
            EspnKeyEventDto(
              id = "g4",
              clock = EspnClockDto("78'"),
              period = EspnPeriodDto(2),
              scoringPlay = true,
              type = EspnDetailTypeDto(text = "Goal"),
              team = EspnTeamRefDto("20"),
              participants = listOf(EspnParticipantDto(EspnAthleteDto(displayName = "Diaz"))),
            ),
          ),
        )
      }

      override suspend fun getTeamSchedule(
        league: String,
        teamId: String,
        fixture: Boolean?,
      ): EspnTeamScheduleResponse = EspnTeamScheduleResponse()

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse =
        EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val detail = repo.getMatchDetail("eng.1", "m_ht").getOrThrow()
    val ht = computeHalfTimeSummary(
      events = detail.events,
      status = detail.match.status,
      minuteDisplay = detail.match.minuteDisplay,
    )

    assertTrue(ht.showDivider)
    assertEquals(1, ht.homeFirstHalfGoals)
    assertEquals(1, ht.awayFirstHalfGoals)
    assertEquals(listOf("78'", "45+1'"), ht.secondHalfEvents.map { it.clock })
    assertEquals(listOf("45+6'", "14'"), ht.firstHalfEvents.map { it.clock })
  }

  @Test
  fun `demotes failing cdn host globally and remembers winning logo url across screens`() {
    com.example.ui.components.LogoCdnRouter.resetForTesting()
    val cacheKey = com.example.ui.components.buildLogoCacheKey(
      logoUrl = "https://a.espncdn.com/i/teamlogos/soccer/500/363.png",
      teamId = "363",
      targetPx = 160,
    )
    com.example.ui.components.LogoCdnRouter.markHostFailed("https://a.espncdn.com/i/teamlogos/soccer/500/363.png")
    com.example.ui.components.LogoCdnRouter.markUrlSucceeded(
      cacheKey = cacheKey,
      url = "https://a1.espncdn.com/i/teamlogos/soccer/500/363.png",
    )

    // Another team on another screen immediately gets the healthy host first without waiting on the failed host
    val otherTeamAttempts = com.example.ui.components.buildLogoAttemptUrls(
      logoUrl = "https://a.espncdn.com/i/teamlogos/soccer/500/86.png",
      teamId = "86",
      targetPx = 160,
    )
    assertEquals(
      "https://a1.espncdn.com/combiner/i?img=/i/teamlogos/soccer/500/86.png&w=160&h=160&transparent=true",
      otherTeamAttempts.first(),
    )
    com.example.ui.components.LogoCdnRouter.resetForTesting()
  }

  @Test
  fun `prunes redundant mirror attempts when asset path returns 404 while preserving distinct fallbacks`() {
    com.example.ui.components.LogoCdnRouter.resetForTesting()
    assertTrue(
      com.example.ui.components.LogoCdnRouter.isSameMissingAsset(
        failedUrl = "https://a.espncdn.com/combiner/i?img=/i/leaguelogos/soccer/500/3946.png&w=128&h=128&transparent=true",
        candidateUrl = "https://a1.espncdn.com/i/leaguelogos/soccer/500/3946.png",
      ),
    )
    assertFalse(
      com.example.ui.components.LogoCdnRouter.isSameMissingAsset(
        failedUrl = "https://a.espncdn.com/combiner/i?img=/i/leaguelogos/soccer/500/3946.png&w=128&h=128&transparent=true",
        candidateUrl = "https://imagecache.365scores.com/image/upload/Competitions/7",
      ),
    )

    com.example.ui.components.LogoCdnRouter.markPathNotFound(
      "https://a.espncdn.com/combiner/i?img=/i/teamlogos/soccer/500/99999.png&w=160&h=160&transparent=true",
    )
    val prunedAttempts = com.example.ui.components.buildLogoAttemptUrls(
      logoUrl = "https://imagecache.365scores.com/image/upload/Competitors/99999",
      teamId = "99999",
      targetPx = 160,
    )
    assertEquals(listOf("https://imagecache.365scores.com/image/upload/Competitors/99999"), prunedAttempts)
    com.example.ui.components.LogoCdnRouter.resetForTesting()
  }

  @Test
  fun `fetches matches using single all-endpoint request and resolves canonical league slugs`() = runTest {
    val requestedLeagues = mutableListOf<String>()
    var liveScore = "0"
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        requestedLeagues += league
        if (league != "all") return EspnScoreboardResponse()
        return EspnScoreboardResponse(
          events = listOf(
            EspnEventDto(
              id = "all_1",
              date = "2026-12-05T17:30Z",
              season = com.example.data.remote.EspnSeasonDto(
                slug = "2026-27-english-premier-league",
                displayName = "2026-27 English Premier League",
              ),
              competitions = listOf(
                EspnCompetitionDto(
                  id = "all_1",
                  status = EspnStatusDto(
                    displayClock = "35'",
                    type = EspnStatusTypeDto(state = "in", completed = false),
                  ),
                  competitors = listOf(
                    EspnCompetitorDto(homeAway = "home", score = liveScore, team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                    EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "20", displayName = "Chelsea")),
                  ),
                ),
              ),
            ),
            EspnEventDto(
              id = "all_2",
              date = "2026-12-05T19:00Z",
              season = com.example.data.remote.EspnSeasonDto(
                slug = "2026-27-saudi-pro-league",
                displayName = "2026-27 Saudi Pro League",
              ),
              competitions = listOf(
                EspnCompetitionDto(
                  id = "all_2",
                  status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                  competitors = listOf(
                    EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "901", displayName = "Al Hilal")),
                    EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "902", displayName = "Al Nassr")),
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
      ) = EspnScoreboardResponse()

      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()

      override suspend fun getTeamSchedule(
        league: String,
        teamId: String,
        fixture: Boolean?,
      ): EspnTeamScheduleResponse = EspnTeamScheduleResponse()

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse =
        EspnStandingsResponse()
    }

    var currentFetchTs = 1_000L
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String) =
        retrofitRawResponse(
          body = api.getScoreboard(league, dates),
          networkCode = 200,
          networkTs = currentFetchTs,
        )
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) =
        retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getMatchSummary(league: String, eventId: String) =
        retrofit2.Response.success(EspnMatchSummaryResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) =
        retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) =
        retrofit2.Response.success(EspnStandingsResponse())
    }
    val repo = FootballRepository(
      api = api,
      scores365Api = null,
      rawApi = rawApi,
    )
    val day = MatchDay(2026, 12, 5)
    val matches = repo.getMatchesForDate(day).getOrThrow()

    assertEquals(listOf("all"), requestedLeagues)
    assertEquals(2, matches.size)
    assertEquals("eng.1", matches[0].leagueSlug)
    assertEquals("الدوري الإنجليزي الممتاز", matches[0].leagueArabicName)
    assertEquals("https://a.espncdn.com/i/leaguelogos/soccer/500/23.png", matches[0].leagueLogoUrl)
    assertEquals("ksa.1", matches[1].leagueSlug)
    assertEquals("دوري روشن السعودي", matches[1].leagueArabicName)

    liveScore = "2"
    currentFetchTs = 2_000L
    val refreshed = repo.refreshLiveMatches(day).getOrThrow()
    assertEquals(listOf("all", "all"), requestedLeagues)
    assertEquals(2, refreshed.first { it.id == "all_1" }.homeTeam.score)
  }

  @Test
  fun `caches match detail in memory for instant reopen`() = runTest {
    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null)
    assertEquals(null, repo.getCachedMatchDetail("m_cached"))

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse(
        header = EspnSummaryHeaderDto(
          id = eventId,
          league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
          competitions = listOf(
            EspnCompetitionDto(
              id = eventId,
              date = "2026-11-29T18:00Z",
              status = EspnStatusDto(type = EspnStatusTypeDto(state = "post", completed = true)),
              competitors = listOf(
                EspnCompetitorDto(homeAway = "home", score = "1", team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "20", displayName = "Chelsea")),
              ),
            ),
          ),
        ),
      )

      override suspend fun getTeamSchedule(
        league: String,
        teamId: String,
        fixture: Boolean?,
      ): EspnTeamScheduleResponse = EspnTeamScheduleResponse()

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse =
        EspnStandingsResponse()
    }

    val cachingRepo = FootballRepository(api = api, scores365Api = null)
    val loaded = cachingRepo.getMatchDetail("eng.1", "m_cached").getOrThrow()
    val cached = cachingRepo.getCachedMatchDetail("m_cached")
    assertEquals(loaded, cached)
    assertTrue(cachingRepo.isMatchDetailFresh("m_cached"))
  }

  @Test
  fun `organizes 4-2-3-1 starters into exact tactical lines and left-to-right flanks`() {
    // Matches real ESPN raw roster array order where CD-L, CD-R appear before LB, RB and AM before LM, RM, F
    val rawEspnOrder = listOf(
      MatchLineupPlayer("Martínez", "1", "G", true, formationPlace = 1, positionName = "Goalkeeper"),
      MatchLineupPlayer("Colwill", "6", "CD-L", true, formationPlace = 6, positionName = "Center Left Defender"),
      MatchLineupPlayer("Acheampong", "5", "CD-R", true, formationPlace = 5, positionName = "Center Right Defender"),
      MatchLineupPlayer("Chavarría", "3", "LB", true, formationPlace = 3, positionName = "Left Back"),
      MatchLineupPlayer("Palestra", "2", "RB", true, formationPlace = 2, positionName = "Right Back"),
      MatchLineupPlayer("Rogers", "10", "AM", true, formationPlace = 10, positionName = "Attacking Midfielder"),
      MatchLineupPlayer("Lavia", "45", "LM", true, formationPlace = 4, positionName = "Left Midfielder"),
      MatchLineupPlayer("Caicedo", "25", "RM", true, formationPlace = 8, positionName = "Right Midfielder"),
      MatchLineupPlayer("Welbeck", "18", "F", true, formationPlace = 9, positionName = "Forward"),
      MatchLineupPlayer("Neto", "7", "AM-L", true, formationPlace = 11, positionName = "Attacking Midfielder Left"),
      MatchLineupPlayer("Palmer", "20", "AM-R", true, formationPlace = 7, positionName = "Attacking Midfielder Right"),
    )

    val linesTopToBottom = organizePlayersIntoLines(
      starters = rawEspnOrder,
      formation = "4-2-3-1",
      isAway = true,
    )

    assertEquals(5, linesTopToBottom.size)
    assertEquals(listOf("Welbeck"), linesTopToBottom[0].map { it.name })
    assertEquals(listOf("Neto", "Rogers", "Palmer"), linesTopToBottom[1].map { it.name })
    assertEquals(listOf("Lavia", "Caicedo"), linesTopToBottom[2].map { it.name })
    assertEquals(listOf("Chavarría", "Colwill", "Acheampong", "Palestra"), linesTopToBottom[3].map { it.name })
    assertEquals(listOf("Martínez"), linesTopToBottom[4].map { it.name })
  }

  @Test
  fun `fetches real absent players from 365scores supplement and excludes coach and SUB forward mislabel`() = runTest {
    val espnApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        return EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = "2026-12-05T17:30Z",
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "in", completed = false)),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "363", displayName = "Chelsea")),
                  EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "364", displayName = "Liverpool")),
                ),
              ),
            ),
          ),
          rosters = listOf(
            EspnRosterDto(
              homeAway = "home",
              formation = "4-2-3-1",
              team = EspnTeamDto(id = "363"),
              roster = listOf(
                EspnRosterEntryDto(
                  active = true,
                  starter = false,
                  jersey = "4",
                  position = EspnPositionDto(abbreviation = "SUB", displayName = "Substitute"),
                  athlete = EspnAthleteDto(displayName = "Tosin Adarabioyo"),
                ),
                EspnRosterEntryDto(
                  active = false,
                  starter = false,
                  reason = "Injured",
                  jersey = "14",
                  position = EspnPositionDto(abbreviation = "SUB", displayName = "Substitute"),
                  athlete = EspnAthleteDto(displayName = "Trevoh Chalobah"),
                ),
              ),
            ),
          ),
        )
      }

      override suspend fun getTeamSchedule(
        league: String,
        teamId: String,
        fixture: Boolean?,
      ): EspnTeamScheduleResponse = EspnTeamScheduleResponse()

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse =
        EspnStandingsResponse()
    }

    val fake365Api = object : Scores365Api {
      override suspend fun getGamesForDate(startDate: String, endDate: String): Scores365AllScoresResponse {
        return Scores365AllScoresResponse(
          games = listOf(
            Scores365GameSummaryDto(
              id = 4741968L,
              startTime = "2026-12-05T20:30:00+03:00",
              homeCompetitor = Scores365CompetitorDto(id = 10L, name = "تشيلسي", nameForURL = "chelsea"),
              awayCompetitor = Scores365CompetitorDto(id = 11L, name = "ليفربول", nameForURL = "liverpool"),
            ),
          ),
        )
      }

      override suspend fun getGameDetails(gameId: Long): Scores365GameDetailResponse {
        return Scores365GameDetailResponse(
          game = Scores365GameDetailDto(
            id = gameId,
            members = listOf(
              Scores365RootMemberDto(id = 1001L, name = "ريس جيمس", jerseyNumber = 24),
              Scores365RootMemberDto(id = 1002L, name = "إنزو فرنانديز", jerseyNumber = 8),
              Scores365RootMemberDto(id = 1003L, name = "كودي جاكبو", jerseyNumber = 18),
              Scores365RootMemberDto(id = 1004L, name = "المدرب", jerseyNumber = null),
            ),
            homeCompetitor = Scores365CompetitorDto(
              id = 10L,
              name = "تشيلسي",
              lineups = Scores365LineupsDto(
                members = listOf(
                  Scores365LineupMemberDto(
                    id = 1001L,
                    status = 3,
                    statusText = "Missing",
                    position = Scores365PositionDto(name = "الدفاع", shortName = "Defender"),
                    injury = Scores365AbsenceDetailDto(reason = "اصابة الركبة"),
                  ),
                  Scores365LineupMemberDto(
                    id = 1002L,
                    status = 3,
                    statusText = "Missing",
                    position = Scores365PositionDto(name = "الوسط", shortName = "Midfielder"),
                    suspension = Scores365AbsenceDetailDto(reason = "إيقاف لتراكم البطاقات"),
                  ),
                  Scores365LineupMemberDto(
                    id = 1004L,
                    status = 4,
                    statusText = "Management",
                  ),
                ),
              ),
            ),
            awayCompetitor = Scores365CompetitorDto(
              id = 11L,
              name = "ليفربول",
              lineups = Scores365LineupsDto(
                members = listOf(
                  Scores365LineupMemberDto(
                    id = 1003L,
                    status = 3,
                    statusText = "Missing",
                    position = Scores365PositionDto(name = "الهجوم", shortName = "Attacker"),
                    injury = Scores365AbsenceDetailDto(reason = "اصابة في اوتار الركبة"),
                  ),
                ),
              ),
            ),
          ),
        )
      }
    }

    val repo = FootballRepository(api = espnApi, scores365Api = fake365Api)
    val detail = repo.getMatchDetail("eng.1", "401879213").getOrThrow()

    // Substitute with abbreviation="SUB" and active=false must not carry an erroneous "هجوم" position
    val espnAbsent = detail.homeAbsent.first { it.jersey == "14" }
    assertEquals("", espnAbsent.position)

    // Home absents include both ESPN inactive player and 365Scores injured/suspended players, excluding Management (status=4)
    assertTrue(detail.homeAbsent.any { it.name == "ريس جيمس" && it.reasonType == AbsenceReasonType.INJURY && it.reasonLabel == "إصابة الركبة" })
    assertTrue(detail.homeAbsent.any { it.name == "إنزو فرنانديز" && it.reasonType == AbsenceReasonType.SUSPENSION && it.reasonLabel == "إيقاف لتراكم البطاقات" })
    assertTrue(detail.homeAbsent.none { it.name == "المدرب" })

    // Away absents include Liverpool injured player with normalized Arabic reason
    assertEquals(1, detail.awayAbsent.size)
    assertEquals("كودي جاكبو", detail.awayAbsent[0].name)
    assertEquals("هجوم", detail.awayAbsent[0].position)
    assertEquals("إصابة في أوتار الركبة", detail.awayAbsent[0].reasonLabel)
  }

  @Test
  fun `fetches deduplicates and caches team season matches across multiple competitions`() = runTest {
    val requestedFixtures = mutableListOf<Pair<String, Boolean?>>()
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()

      override suspend fun getTeamSchedule(
        league: String,
        teamId: String,
        fixture: Boolean?,
      ): EspnTeamScheduleResponse {
        requestedFixtures += league to fixture
        if (league != "all" || teamId != "86") return EspnTeamScheduleResponse()

        val teamHeader = EspnTeamScheduleHeaderDto(
          id = "86",
          displayName = "Real Madrid",
          recordSummary = "12-3-1",
          standingSummary = "1st in LALIGA",
        )

        return if (fixture == true) {
          EspnTeamScheduleResponse(
            team = teamHeader,
            events = listOf(
              EspnTeamScheduleEventDto(
                id = "ev_ucl",
                date = "2026-12-09T20:00Z",
                league = EspnLeagueDto(id = "2", name = "UEFA Champions League", slug = "uefa.champions"),
                competitions = listOf(
                  EspnTeamScheduleCompetitionDto(
                    id = "ev_ucl",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnTeamScheduleCompetitorDto(
                        homeAway = "home",
                        team = EspnTeamDto(id = "359", displayName = "Arsenal", abbreviation = "ARS"),
                      ),
                      EspnTeamScheduleCompetitorDto(
                        homeAway = "away",
                        team = EspnTeamDto(id = "86", displayName = "Real Madrid", abbreviation = "RMA"),
                      ),
                    ),
                  ),
                ),
              ),
              EspnTeamScheduleEventDto(
                id = "ev_copa",
                date = "2027-01-06T20:00Z",
                league = EspnLeagueDto(id = "80", name = "Spanish Copa del Rey", slug = "esp.copa_del_rey"),
                competitions = listOf(
                  EspnTeamScheduleCompetitionDto(
                    id = "ev_copa",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnTeamScheduleCompetitorDto(
                        homeAway = "home",
                        team = EspnTeamDto(id = "86", displayName = "Real Madrid", abbreviation = "RMA"),
                      ),
                      EspnTeamScheduleCompetitorDto(
                        homeAway = "away",
                        team = EspnTeamDto(id = "90", displayName = "Sevilla", abbreviation = "SEV"),
                      ),
                    ),
                  ),
                ),
              ),
            ),
          )
        } else {
          EspnTeamScheduleResponse(
            team = teamHeader,
            events = listOf(
              EspnTeamScheduleEventDto(
                id = "ev_laliga",
                date = "2026-12-05T15:15Z",
                league = EspnLeagueDto(id = "15", name = "Spanish LALIGA", slug = "esp.1"),
                competitions = listOf(
                  EspnTeamScheduleCompetitionDto(
                    id = "ev_laliga",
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
            ),
          )
        }
      }

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse =
        EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val schedule = repo.getTeamSeasonMatches(
      teamId = "86",
      hintLeagueSlug = "esp.1",
      teamArabicName = "ريال مدريد",
    ).getOrThrow()

    assertEquals(setOf("all" to null, "all" to true), requestedFixtures.toSet())
    assertEquals("ريال مدريد", schedule.teamArabicName)
    assertEquals(3, schedule.matches.size)
    assertEquals(3, schedule.competitions.size)
    assertEquals(listOf("uefa.champions", "esp.1", "esp.copa_del_rey"), schedule.competitions.map { it.slug })

    val finishedLeagueMatch = schedule.matches.first { it.id == "ev_laliga" }
    assertEquals(MatchStatus.FINISHED, finishedLeagueMatch.status)
    assertEquals(3, finishedLeagueMatch.homeTeam.score)
    assertEquals(1, finishedLeagueMatch.awayTeam.score)
    assertEquals("الدوري الإسباني", finishedLeagueMatch.leagueArabicName)

    assertEquals(schedule, repo.getCachedTeamSeason("86"))
  }

  @Test
  fun `parses and caches league standings with ties, zones, and Arabic group names`() = runTest {
    var standingsCallCount = 0
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(
        league: String,
        teamId: String,
        fixture: Boolean?,
      ): EspnTeamScheduleResponse = EspnTeamScheduleResponse()

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse {
        standingsCallCount += 1
        return EspnStandingsResponse(
          name = "LaLiga",
          children = listOf(
            EspnStandingsChildDto(
              name = "Group A",
              standings = EspnStandingsTableDto(
                seasonDisplayName = "2026-27",
                entries = listOf(
                  EspnStandingsEntryDto(
                    team = EspnTeamDto(id = "83", displayName = "Barcelona", abbreviation = "BAR"),
                    note = EspnStandingsNoteDto(color = "#81D6AC", description = "Champions League", rank = 2),
                    stats = listOf(
                      EspnStandingsStatDto(name = "rank", value = 2.0),
                      EspnStandingsStatDto(name = "gamesPlayed", value = 15.0),
                      EspnStandingsStatDto(name = "wins", value = 11.0),
                      EspnStandingsStatDto(name = "ties", value = 2.0),
                      EspnStandingsStatDto(name = "losses", value = 2.0),
                      EspnStandingsStatDto(name = "pointsFor", value = 36.0),
                      EspnStandingsStatDto(name = "pointsAgainst", value = 14.0),
                      EspnStandingsStatDto(name = "pointDifferential", value = 22.0),
                      EspnStandingsStatDto(name = "points", value = 35.0),
                    ),
                  ),
                  EspnStandingsEntryDto(
                    team = EspnTeamDto(id = "86", displayName = "Real Madrid", abbreviation = "RMA"),
                    note = EspnStandingsNoteDto(color = "#81D6AC", description = "Champions League", rank = 1),
                    stats = listOf(
                      EspnStandingsStatDto(name = "rank", value = 1.0),
                      EspnStandingsStatDto(name = "gamesPlayed", value = 15.0),
                      EspnStandingsStatDto(name = "wins", value = 12.0),
                      EspnStandingsStatDto(name = "ties", value = 2.0),
                      EspnStandingsStatDto(name = "losses", value = 1.0),
                      EspnStandingsStatDto(name = "pointsFor", value = 38.0),
                      EspnStandingsStatDto(name = "pointsAgainst", value = 10.0),
                      EspnStandingsStatDto(name = "pointDifferential", value = 28.0),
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

    val repo = FootballRepository(api = api, scores365Api = null)
    val first = repo.getLeagueStandings("esp.1").getOrThrow()
    assertEquals(1, standingsCallCount)
    assertEquals("الدوري الإسباني", first.leagueArabicName)
    assertEquals("2026-27", first.seasonDisplayName)
    assertEquals(1, first.groups.size)
    assertEquals("المجموعة A", first.groups[0].groupName)
    assertEquals(null, com.example.data.remote.LeagueCatalog.translateStandingGroupName("Standings"))

    val top = first.groups[0].entries[0]
    assertEquals(1, top.rank)
    assertEquals("ريال مدريد", top.teamArabicName)
    assertEquals(15, top.played)
    assertEquals(12, top.won)
    assertEquals(2, top.drawn)
    assertEquals(1, top.lost)
    assertEquals(38, top.goalsFor)
    assertEquals(10, top.goalsAgainst)
    assertEquals(28, top.goalDifference)
    assertEquals(38, top.points)
    assertEquals("دوري أبطال أوروبا", top.zoneLabel)

    val cached = repo.getLeagueStandings("esp.1").getOrThrow()
    assertEquals(1, standingsCallCount)
    assertEquals(first, cached)
    assertEquals(first, repo.getCachedLeagueStandings("esp.1"))
  }

  @Test
  fun `prioritizes knockout phase over week number and resolves cached team info`() = runTest {
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        return EspnScoreboardResponse(
          leagues = listOf(EspnLeagueDto(id = "esp.1", name = "LaLiga", slug = "esp.1")),
          events = listOf(
            EspnEventDto(
              id = "m_cache_team",
              date = "2026-11-29T18:00Z",
              competitions = listOf(
                EspnCompetitionDto(
                  id = "m_cache_team",
                  status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                  competitors = listOf(
                    EspnCompetitorDto(
                      homeAway = "home",
                      team = EspnTeamDto(id = "86", displayName = "Real Madrid", abbreviation = "RMA"),
                    ),
                    EspnCompetitorDto(
                      homeAway = "away",
                      team = EspnTeamDto(id = "83", displayName = "Barcelona", abbreviation = "BAR"),
                    ),
                  ),
                ),
              ),
            ),
          ),
        )
      }

      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()

      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        return EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            league = EspnLeagueDto(id = "2", name = "UEFA Champions League", slug = "uefa.champions"),
            week = EspnWeekDto(number = 9, text = "Round of 16"),
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = "2026-12-10T20:00Z",
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                  EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "83", displayName = "Barcelona")),
                ),
              ),
            ),
          ),
        )
      }

      override suspend fun getTeamSchedule(
        league: String,
        teamId: String,
        fixture: Boolean?,
      ): EspnTeamScheduleResponse = EspnTeamScheduleResponse()

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse =
        EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    repo.getMatchesForDate(MatchDay(2026, 11, 29)).getOrThrow()

    val cachedMadrid = repo.getCachedTeamInfo("86")
    assertEquals("ريال مدريد", cachedMadrid?.arabicName)

    val detail = repo.getMatchDetail("uefa.champions", "m_ucl_ko").getOrThrow()
    assertEquals("دور الـ 16", detail.roundLabel)
  }

  @Test
  fun `identifies missed penalty highlights and filters non highlight events`() = runTest {
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        return EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = "2026-11-29T18:00Z",
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "post", completed = true)),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", score = "1", team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                  EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "20", displayName = "Liverpool")),
                ),
              ),
            ),
          ),
          keyEvents = listOf(
            EspnKeyEventDto(
              id = "ev_pen_scored",
              clock = EspnClockDto("18'"),
              period = EspnPeriodDto(1),
              scoringPlay = true,
              type = EspnDetailTypeDto(text = "Goal - Penalty"),
              team = EspnTeamRefDto("10"),
              participants = listOf(EspnParticipantDto(EspnAthleteDto(displayName = "Bukayo Saka"))),
            ),
            EspnKeyEventDto(
              id = "ev_pen_missed",
              clock = EspnClockDto("37'"),
              period = EspnPeriodDto(1),
              scoringPlay = false,
              type = EspnDetailTypeDto(text = "Penalty - Saved"),
              team = EspnTeamRefDto("20"),
              participants = listOf(EspnParticipantDto(EspnAthleteDto(displayName = "Mohamed Salah"))),
            ),
            EspnKeyEventDto(
              id = "ev_yellow",
              clock = EspnClockDto("41'"),
              period = EspnPeriodDto(1),
              scoringPlay = false,
              type = EspnDetailTypeDto(text = "Yellow Card"),
              team = EspnTeamRefDto("20"),
              participants = listOf(EspnParticipantDto(EspnAthleteDto(displayName = "Alexis Mac Allister"))),
            ),
            EspnKeyEventDto(
              id = "ev_red",
              clock = EspnClockDto("75'"),
              period = EspnPeriodDto(2),
              scoringPlay = false,
              type = EspnDetailTypeDto(text = "Red Card"),
              team = EspnTeamRefDto("20"),
              participants = listOf(EspnParticipantDto(EspnAthleteDto(displayName = "Virgil van Dijk"))),
            ),
            EspnKeyEventDto(
              id = "ev_sub",
              clock = EspnClockDto("80'"),
              period = EspnPeriodDto(2),
              scoringPlay = false,
              type = EspnDetailTypeDto(text = "Substitution"),
              team = EspnTeamRefDto("10"),
              participants = listOf(
                EspnParticipantDto(EspnAthleteDto(displayName = "Gabriel Martinelli")),
                EspnParticipantDto(EspnAthleteDto(displayName = "Leandro Trossard")),
              ),
            ),
          ),
        )
      }

      override suspend fun getTeamSchedule(
        league: String,
        teamId: String,
        fixture: Boolean?,
      ): EspnTeamScheduleResponse = EspnTeamScheduleResponse()

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse =
        EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val detail = repo.getMatchDetail("eng.1", "m_highlights").getOrThrow()

    val missedPenalty = detail.events.first { it.id == "ev_pen_missed" }
    assertEquals(MatchEventType.MISSED_PENALTY, missedPenalty.type)
    assertTrue(missedPenalty.type.isHighlightEvent())

    val highlights = detail.events.filter { it.type.isHighlightEvent() }
    assertEquals(
      listOf(MatchEventType.RED_CARD, MatchEventType.MISSED_PENALTY, MatchEventType.PENALTY_GOAL),
      highlights.map { it.type },
    )
    assertFalse(MatchEventType.YELLOW_CARD.isHighlightEvent())
    assertFalse(MatchEventType.SUBSTITUTION.isHighlightEvent())

    // Missed penalty must not increment half-time score
    val ht = computeHalfTimeSummary(
      events = detail.events,
      status = detail.match.status,
      minuteDisplay = detail.match.minuteDisplay,
    )
    assertEquals(1, ht.homeFirstHalfGoals)
    assertEquals(0, ht.awayFirstHalfGoals)
  }

  @Test
  fun `resolves distinct standing zone colors separating europa league from conference league`() = runTest {
    val clHex = LeagueCatalog.resolveStandingZoneColorHex("UEFA Champions League", "#81D6AC")
    val uelHex = LeagueCatalog.resolveStandingZoneColorHex("UEFA Europa League", "#C4B5FD")
    val ueclHex = LeagueCatalog.resolveStandingZoneColorHex("UEFA Conference League Qualifiers", "#C4B5FD")

    assertEquals("#3B82F6", clHex)
    assertEquals("#F97316", uelHex)
    assertEquals("#A855F7", ueclHex)
    assertNotEquals(clHex, uelHex)
    assertNotEquals(uelHex, ueclHex)

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse {
        return EspnStandingsResponse(
          name = "Premier League",
          children = listOf(
            EspnStandingsChildDto(
              name = "Standings",
              standings = EspnStandingsTableDto(
                entries = listOf(
                  EspnStandingsEntryDto(
                    team = EspnTeamDto(id = "10", displayName = "Arsenal"),
                    note = EspnStandingsNoteDto(color = "#A1A1AA", description = "Europa League", rank = 5),
                    stats = listOf(
                      EspnStandingsStatDto(name = "rank", value = 5.0),
                      EspnStandingsStatDto(name = "points", value = 30.0),
                    ),
                  ),
                  EspnStandingsEntryDto(
                    team = EspnTeamDto(id = "20", displayName = "Chelsea"),
                    note = EspnStandingsNoteDto(color = "#A1A1AA", description = "Conference League", rank = 6),
                    stats = listOf(
                      EspnStandingsStatDto(name = "rank", value = 6.0),
                      EspnStandingsStatDto(name = "points", value = 28.0),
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
    val standings = repo.getLeagueStandings("eng.1").getOrThrow()
    val entries = standings.groups.first().entries
    assertEquals("#F97316", entries[0].zoneColorHex)
    assertEquals("#A855F7", entries[1].zoneColorHex)
    assertNotEquals(entries[0].zoneColorHex, entries[1].zoneColorHex)
  }

  @Test
  fun `translates accented european names cleanly and adopts 365scores arabic lineup names`() = runTest {
    assertEquals("كيليان مبابي", ArabicFootballTranslator.translatePersonName("Kylian Mbappé"))
    assertEquals("عثمان ديمبيلي", ArabicFootballTranslator.translatePersonName("Ousmane Dembélé"))
    assertEquals("ترينت ألكسندر أرنولد", ArabicFootballTranslator.translatePersonName("Trent Alexander-Arnold"))

    assertEquals("فان دايك", formatPitchPlayerName("فيرجيل فان دايك"))
    assertEquals("ألكسندر أرنولد", formatPitchPlayerName("ترينت ألكسندر أرنولد"))
    assertEquals("ساكا", formatPitchPlayerName("م. ساكا"))

    val espnApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        return EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = "2026-12-05T17:30Z",
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "post", completed = true)),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "364", displayName = "Liverpool")),
                  EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "363", displayName = "Chelsea")),
                ),
              ),
            ),
          ),
          rosters = listOf(
            EspnRosterDto(
              homeAway = "home",
              formation = "4-3-3",
              team = EspnTeamDto(id = "364"),
              roster = listOf(
                EspnRosterEntryDto(
                  active = true,
                  starter = true,
                  jersey = "4",
                  formationPlace = "5",
                  position = EspnPositionDto(abbreviation = "CD", displayName = "Defender"),
                  athlete = EspnAthleteDto(shortName = "V. van Dijk", displayName = "Virgil van Dijk"),
                ),
                EspnRosterEntryDto(
                  active = true,
                  starter = true,
                  jersey = "11",
                  formationPlace = "7",
                  position = EspnPositionDto(abbreviation = "F", displayName = "Forward"),
                  athlete = EspnAthleteDto(shortName = "M. Salah", displayName = "Mohamed Salah"),
                ),
              ),
            ),
          ),
        )
      }

      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    val fake365Api = object : Scores365Api {
      override suspend fun getGamesForDate(startDate: String, endDate: String): Scores365AllScoresResponse {
        return Scores365AllScoresResponse(
          games = listOf(
            Scores365GameSummaryDto(
              id = 998877L,
              startTime = "2026-12-05T20:30:00+03:00",
              homeCompetitor = Scores365CompetitorDto(id = 11L, name = "ليفربول", nameForURL = "liverpool"),
              awayCompetitor = Scores365CompetitorDto(id = 10L, name = "تشيلسي", nameForURL = "chelsea"),
            ),
          ),
        )
      }

      override suspend fun getGameDetails(gameId: Long): Scores365GameDetailResponse {
        return Scores365GameDetailResponse(
          game = Scores365GameDetailDto(
            id = gameId,
            members = listOf(
              Scores365RootMemberDto(id = 2001L, name = "فيرجيل فان دايك", jerseyNumber = 4),
              Scores365RootMemberDto(id = 2002L, name = "محمد صلاح", jerseyNumber = 11),
            ),
            homeCompetitor = Scores365CompetitorDto(
              id = 11L,
              name = "ليفربول",
              lineups = Scores365LineupsDto(
                members = listOf(
                  Scores365LineupMemberDto(id = 2001L, status = 1),
                  Scores365LineupMemberDto(id = 2002L, status = 1),
                ),
              ),
            ),
            awayCompetitor = Scores365CompetitorDto(id = 10L, name = "تشيلسي"),
          ),
        )
      }
    }

    val repo = FootballRepository(api = espnApi, scores365Api = fake365Api)
    val detail = repo.getMatchDetail("eng.1", "m_lineup_names").getOrThrow()

    assertEquals("فيرجيل فان دايك", detail.homeLineup.first { it.jersey == "4" }.name)
    assertEquals("محمد صلاح", detail.homeLineup.first { it.jersey == "11" }.name)
  }

  @Test
  fun `partitions match stats into primary overview metrics and expandable extras`() {
    val fewStats = listOf(
      MatchStatItem("الاستحواذ", "55%", "45%", 0.55f, key = "possessionPct"),
      MatchStatItem("إجمالي التسديدات", "12", "9", 0.57f, key = "totalShots"),
      MatchStatItem("على المرمى", "5", "3", 0.62f, key = "shotsOnTarget"),
    )
    val unsplit = partitionMatchStats(fewStats)
    assertEquals(3, unsplit.primary.size)
    assertTrue(unsplit.extra.isEmpty())

    val fullStats = listOf(
      MatchStatItem("الاستحواذ", "61%", "39%", 0.61f, key = "possessionPct"),
      MatchStatItem("إجمالي التسديدات", "18", "7", 0.72f, key = "totalShots"),
      MatchStatItem("على المرمى", "8", "2", 0.80f, key = "shotsOnTarget"),
      MatchStatItem("الركنيات", "6", "3", 0.67f, key = "wonCorners"),
      MatchStatItem("الأخطاء", "10", "14", 0.42f, key = "foulsCommitted"),
      MatchStatItem("التسلل", "2", "1", 0.67f, key = "offsides"),
      MatchStatItem("البطاقات الصفراء", "1", "3", 0.25f, key = "yellowCards"),
      MatchStatItem("التصديات", "2", "7", 0.22f, key = "saves"),
    )
    val partitioned = partitionMatchStats(fullStats)
    assertEquals(
      listOf("possessionPct", "totalShots", "shotsOnTarget", "wonCorners", "foulsCommitted"),
      partitioned.primary.map { it.key },
    )
    assertEquals(
      listOf("offsides", "yellowCards", "saves"),
      partitioned.extra.map { it.key },
    )
  }

  @Test
  fun `getLiveMatches merges overnight carryover live matches and excludes finished yesterday games`() = runTest {
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        if (league != "all") return EspnScoreboardResponse()
        return when (dates) {
          "20261206" -> EspnScoreboardResponse(
            events = listOf(
              EspnEventDto(
                id = "yesterday_live_11pm",
                date = "2026-12-06T20:00Z", // 11:00 PM Makkah, still LIVE past midnight
                season = com.example.data.remote.EspnSeasonDto(slug = "2026-27-spanish-laliga"),
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "yesterday_live_11pm",
                    status = EspnStatusDto(
                      displayClock = "88'",
                      type = EspnStatusTypeDto(state = "in", completed = false),
                    ),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", score = "2", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                      EspnCompetitorDto(homeAway = "away", score = "1", team = EspnTeamDto(id = "1068", displayName = "Atletico Madrid")),
                    ),
                  ),
                ),
              ),
              EspnEventDto(
                id = "yesterday_finished",
                date = "2026-12-06T16:00Z",
                season = com.example.data.remote.EspnSeasonDto(slug = "2026-27-spanish-laliga"),
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "yesterday_finished",
                    status = EspnStatusDto(
                      displayClock = "FT",
                      type = EspnStatusTypeDto(state = "post", completed = true),
                    ),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", score = "1", team = EspnTeamDto(id = "83", displayName = "Barcelona")),
                      EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "85", displayName = "Sevilla")),
                    ),
                  ),
                ),
              ),
            ),
          )
          "20261207" -> EspnScoreboardResponse(
            events = listOf(
              EspnEventDto(
                id = "today_live_game",
                date = "2026-12-07T15:00Z",
                season = com.example.data.remote.EspnSeasonDto(slug = "2026-27-english-premier-league"),
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "today_live_game",
                    status = EspnStatusDto(
                      displayClock = "19'",
                      type = EspnStatusTypeDto(state = "in", completed = false),
                    ),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", score = "1", team = EspnTeamDto(id = "359", displayName = "Arsenal")),
                      EspnCompetitorDto(homeAway = "away", score = "1", team = EspnTeamDto(id = "363", displayName = "Chelsea")),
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

    val repo = FootballRepository(api = api, scores365Api = null)
    val liveMatches = repo.getLiveMatches(
      forceRefresh = true,
      referenceToday = MatchDay(2026, 12, 7),
    ).getOrThrow()

    assertEquals(listOf("today_live_game", "yesterday_live_11pm"), liveMatches.map { it.id })
    assertTrue(liveMatches.all { it.status == MatchStatus.LIVE })
    assertFalse(liveMatches.any { it.id == "yesterday_finished" })
  }

  @Test
  fun `getLiveMatches falls back to tracked leagues when all endpoint is truncated or empty`() = runTest {
    val queriedLeagues = mutableSetOf<String>()
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        queriedLeagues += league
        if (league == "ksa.1" && dates == "20261207") {
          return EspnScoreboardResponse(
            leagues = listOf(EspnLeagueDto(id = "ksa.1", name = "Saudi Pro League", slug = "ksa.1")),
            events = listOf(
              EspnEventDto(
                id = "ksa_live_extra",
                date = "2026-12-07T17:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "ksa_live_extra",
                    status = EspnStatusDto(
                      displayClock = "55'",
                      type = EspnStatusTypeDto(state = "in", completed = false),
                    ),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", score = "2", team = EspnTeamDto(id = "901", displayName = "Al Hilal")),
                      EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "902", displayName = "Al Nassr")),
                    ),
                  ),
                ),
              ),
            ),
          )
        }
        return EspnScoreboardResponse()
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

    val repo = FootballRepository(api = api, scores365Api = null)
    val liveMatches = repo.getLiveMatches(
      forceRefresh = true,
      referenceToday = MatchDay(2026, 12, 7),
    ).getOrThrow()

    assertTrue("all" in queriedLeagues)
    assertTrue("ksa.1" in queriedLeagues)
    assertEquals(listOf("ksa_live_extra"), liveMatches.map { it.id })
  }

  @Test
  fun `resolves champions league from uid and links when season slug is league-phase and never returns ليغويفاس`() = runTest {
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        if (league != "all") return EspnScoreboardResponse()
        return EspnScoreboardResponse(
          leagues = emptyList(),
          events = listOf(
            EspnEventDto(
              id = "ucl_uid_match",
              uid = "s:600~l:2~e:777111",
              date = "2026-12-08T20:00Z",
              season = EspnSeasonDto(slug = "league-phase", displayName = "League Phase"),
              competitions = listOf(
                EspnCompetitionDto(
                  id = "ucl_uid_match",
                  status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                  competitors = listOf(
                    EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                    EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "364", displayName = "Liverpool")),
                  ),
                ),
              ),
            ),
            EspnEventDto(
              id = "uel_link_match",
              date = "2026-12-08T20:00Z",
              season = EspnSeasonDto(slug = "knockout-phase", displayName = "Knockout Phase"),
              links = listOf(
                EspnLinkDto(
                  href = "https://www.espn.com/soccer/scoreboard/_/league/uefa.europa",
                  rel = listOf("league"),
                ),
              ),
              competitions = listOf(
                EspnCompetitionDto(
                  id = "uel_link_match",
                  status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                  competitors = listOf(
                    EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "110", displayName = "AS Roma")),
                    EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "114", displayName = "SSC Napoli")),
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
      ) = EspnScoreboardResponse()

      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val matches = repo.getMatchesForDate(MatchDay(2026, 12, 8)).getOrThrow()

    val ucl = matches.first { it.id == "ucl_uid_match" }
    assertEquals("uefa.champions", ucl.leagueSlug)
    assertEquals("دوري أبطال أوروبا", ucl.leagueArabicName)
    assertFalse(ucl.leagueArabicName.contains("ليغويفاس"))

    val uel = matches.first { it.id == "uel_link_match" }
    assertEquals("uefa.europa", uel.leagueSlug)
    assertEquals("الدوري الأوروبي", uel.leagueArabicName)
    assertEquals("نابولي", uel.awayTeam.arabicName)
  }

  @Test
  fun `espnMoshi parses object-based calendar arrays and string integers without JsonDataException`() {
    val rawScoreboardJson = """
      {
        "leagues": [
          {
            "id": "2",
            "name": "UEFA Champions League",
            "slug": "uefa.champions",
            "calendarStartDate": "2026-09-01T00:00Z",
            "calendarEndDate": "2027-05-31T23:59Z",
            "calendar": [
              {
                "label": "League Phase",
                "startDate": "2026-09-16T00:00Z",
                "endDate": "2027-01-29T23:59Z",
                "entries": [
                  { "label": "Matchday 1", "value": "2026-09-16T00:00Z" },
                  { "label": "Matchday 2", "value": "2026-10-01T00:00Z" }
                ]
              }
            ]
          }
        ],
        "events": [
          {
            "id": "ev_json",
            "uid": "s:600~l:2~e:ev_json",
            "date": "2026-12-09T20:00Z",
            "season": { "slug": "league-phase", "displayName": "League Phase" },
            "competitions": [
              {
                "id": "ev_json",
                "attendance": "75000",
                "status": { "type": { "state": "pre", "completed": false } },
                "competitors": [
                  { "homeAway": "home", "team": { "id": "86", "displayName": "Real Madrid" } },
                  { "homeAway": "away", "team": { "id": "83", "displayName": "Villarreal CF" } }
                ]
              }
            ]
          }
        ]
      }
    """.trimIndent()

    val parsed = NetworkModule.espnMoshi
      .adapter(EspnScoreboardResponse::class.java)
      .fromJson(rawScoreboardJson)!!

    val calendar = parsed.leagues!!.first().calendar!!
    assertTrue(calendar.contains("2026-09-16T00:00Z"))
    assertTrue(calendar.contains("2026-10-01T00:00Z"))
    assertEquals(75000, parsed.events!!.first().competitions!!.first().attendance)

    val rawStandingsJson = """
      {
        "name": "UEFA Champions League",
        "children": [
          {
            "name": "League Phase",
            "standings": {
              "season": "2026",
              "seasonDisplayName": "2026-27",
              "entries": [
                {
                  "note": {
                    "color": "#81D6AC",
                    "description": "Champions League",
                    "rank": "3"
                  },
                  "stats": []
                }
              ]
            }
          }
        ]
      }
    """.trimIndent()
    val parsedStandings = NetworkModule.espnMoshi
      .adapter(EspnStandingsResponse::class.java)
      .fromJson(rawStandingsJson)!!
    assertEquals(2026, parsedStandings.children!!.first().standings!!.season)
    assertEquals(3, parsedStandings.children.first().standings!!.entries!!.first().note!!.rank)
  }

  @Test
  fun `getLeagueSeasonMatches recovers when limit query fails and fails cleanly when all endpoints fail`() = runTest {
    var shouldFailAll = false
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()

      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ): EspnScoreboardResponse {
        if (shouldFailAll) throw IOException("Complete outage")
        // Simulate ESPN rejecting limit=100 on cup/UCL feeds, while limit=null succeeds
        if (dates == null && limit != null) {
          throw IOException("Timeout on limit query")
        }
        val leagueDto = EspnLeagueDto(
          id = "2",
          name = "UEFA Champions League",
          slug = "uefa.champions",
          calendar = listOf("2026-12-09T20:00Z"),
        )
        return when (dates) {
          null -> EspnScoreboardResponse(leagues = listOf(leagueDto), events = emptyList())
          "202612" -> EspnScoreboardResponse(
            leagues = listOf(leagueDto),
            events = listOf(
              EspnEventDto(
                id = "ucl_dec",
                uid = "s:600~l:2~e:ucl_dec",
                date = "2026-12-09T20:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "ucl_dec",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "359", displayName = "Arsenal")),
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

    val repo = FootballRepository(api = api, scores365Api = null)
    val recovered = repo.getLeagueSeasonMatches("uefa.champions").getOrThrow()
    assertEquals("دوري أبطال أوروبا", recovered.leagueArabicName)
    assertEquals(listOf("ucl_dec"), recovered.matches.map { it.id })

    // On a fresh repo where every endpoint throws, getLeagueSeasonMatches must fail rather than mask errors
    shouldFailAll = true
    val failingRepo = FootballRepository(api = api, scores365Api = null)
    val offlineResult = failingRepo.getLeagueSeasonMatches("eng.fa", forceRefresh = true)
    assertTrue(offlineResult.isFailure)
  }

  @Test
  fun `getLeagueStandings and getLeagueSeasonMatches return clean empty states on HTTP 404`() = runTest {
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ): EspnScoreboardResponse {
        val body = """{"message":"not found"}""".toResponseBody("application/json".toMediaTypeOrNull())
        throw HttpException(Response.error<EspnScoreboardResponse>(404, body))
      }
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse {
        val body = """{"message":"not found"}""".toResponseBody("application/json".toMediaTypeOrNull())
        throw HttpException(Response.error<EspnStandingsResponse>(404, body))
      }
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val standings = repo.getLeagueStandings("eng.fa").getOrThrow()
    assertEquals("كأس الاتحاد الإنجليزي", standings.leagueArabicName)
    assertTrue(standings.groups.isEmpty())

    val season = repo.getLeagueSeasonMatches("caf.champions").getOrThrow()
    assertEquals("دوري أبطال أفريقيا", season.leagueArabicName)
    assertTrue(season.matches.isEmpty())
  }

  @Test
  fun `ArabicFootballTranslator and LeagueCatalog cover hyphenated text, clubs, stadiums, stats, and groups`() {
    val translatedStageText = ArabicFootballTranslator.toArabicText("league-phase", stripClubCodes = false)
    assertFalse(translatedStageText.contains("ليغويفاس"))
    assertEquals("الدوري مرحلة", translatedStageText)

    assertEquals("فياريال", ArabicFootballTranslator.translateTeamName("Villarreal CF", null))
    assertEquals("نابولي", ArabicFootballTranslator.translateTeamName("SSC Napoli", null))
    assertEquals("باير ليفركوزن", ArabicFootballTranslator.translateTeamName("Bayer 04 Leverkusen", null))

    assertEquals("سانتياغو برنابيو", ArabicFootballTranslator.translateLocation("Santiago Bernabeu"))
    assertEquals("المملكة أرينا", ArabicFootballTranslator.translateLocation("Kingdom Arena"))

    assertEquals("الأهداف المتوقعة", LeagueCatalog.arabicStatLabel("expectedgoals", "Expected Goals"))
    assertEquals("الموسم المنتظم", LeagueCatalog.translateStandingGroupName("Regular Season"))
    assertEquals("القسم الشرقي", LeagueCatalog.translateStandingGroupName("Eastern Conference"))
    assertEquals("بطولة الذهاب (أبيرتورا)", LeagueCatalog.translateStandingGroupName("Apertura"))
  }

  @Test
  fun `team and league translations strip numbers brackets sponsors and resolve canonical aliases`() {
    val digitsRegex = Regex("[\\d٠-٩]")
    val bracketsRegex = Regex("[()\\[\\]{}]")

    val sampleTeams = listOf(
      "FC Schalke 04" to "شالكه",
      "Hannover 96" to "هانوفر",
      "SV Darmstadt 98" to "دارمشتات",
      "1. FC Heidenheim 1846" to "هايدنهايم",
      "TSV 1860 Munich" to "ميونخ",
      "Como 1907" to "كومو",
      "Parma Calcio 1913" to "بارما",
      "FSV Mainz 05" to "ماينز",
      "Al-Hilal (KSA)" to "الهلال",
      "Al Ahli Saudi FC" to "الأهلي السعودي",
    )
    sampleTeams.forEach { (raw, expected) ->
      val translated = ArabicFootballTranslator.translateTeamName(raw, null)
      assertEquals("Failed for $raw", expected, translated)
      assertFalse("Unexpected digit in $translated", digitsRegex.containsMatchIn(translated))
      assertFalse("Unexpected bracket in $translated", bracketsRegex.containsMatchIn(translated))
    }

    val unknownTeamWithNoise = ArabicFootballTranslator.translateTeamName("FC Olympia 1922 (ENG)", null)
    assertFalse("Unknown team contained digits: $unknownTeamWithNoise", digitsRegex.containsMatchIn(unknownTeamWithNoise))
    assertFalse("Unknown team contained brackets: $unknownTeamWithNoise", bracketsRegex.containsMatchIn(unknownTeamWithNoise))
    assertTrue(unknownTeamWithNoise.isNotBlank())

    // League aliases & clean digit-free Arabic league titles
    assertEquals("ksa.1", LeagueCatalog.canonicalSlugOrSelf("sau.1"))
    assertEquals("ksa.1", LeagueCatalog.canonicalSlugOrSelf("ksa.pro"))
    assertEquals("uefa.europa.conf", LeagueCatalog.canonicalSlugOrSelf("uefa.conference"))
    assertEquals("afc.champions.two", LeagueCatalog.canonicalSlugOrSelf("afc.champions.2"))
    assertEquals("esp.copa_del_rey", LeagueCatalog.canonicalSlugOrSelf("esp.copa-del-rey"))
    assertEquals("uefa.champions", LeagueCatalog.canonicalSlugFromName("2025-26 UEFA Champions League - League Phase"))
    assertEquals("esp.1", LeagueCatalog.canonicalSlugFromName("2025-26 LaLiga EA Sports (ESP)"))
    assertEquals("fra.1", LeagueCatalog.canonicalSlugFromName("Ligue 1 McDonald's"))
    assertEquals("ita.1", LeagueCatalog.canonicalSlugFromName("Serie A Enilive"))

    val leagueCases = listOf(
      "uefa.champions" to "2025-26 UEFA Champions League - League Phase",
      "esp.1" to "2025-26 LaLiga EA Sports",
      "fra.1" to "Ligue 1 McDonald's",
      "ita.1" to "Serie A Enilive",
      "afc.champions.two" to "AFC Champions League Two 2025/26",
      "sau.1" to "Roshn Saudi League (KSA)",
      "custom.99" to "2026 Super Cup (KSA) - Group Stage",
    )
    leagueCases.forEach { (slug, rawName) ->
      val arabicLeague = LeagueCatalog.arabicLeagueName(slug, rawName)
      assertFalse("League name contained digits: $arabicLeague", digitsRegex.containsMatchIn(arabicLeague))
      assertFalse("League name contained brackets: $arabicLeague", bracketsRegex.containsMatchIn(arabicLeague))
      assertFalse("League name leaked лиغويفاس: $arabicLeague", arabicLeague.contains("ليغويفاس"))
      assertFalse("League name leaked 'all': $arabicLeague", arabicLeague.equals("all", ignoreCase = true))
    }
    assertEquals("دوري أبطال آسيا الثاني", LeagueCatalog.arabicLeagueName("afc.champions.2", ""))
  }

  @Test
  fun `getMatchesForDate and getTeamSeasonMatches normalize alias slugs and clean noisy names`() = runTest {
    val digitsRegex = Regex("[\\d٠-٩]")
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        if (league != "all") return EspnScoreboardResponse()
        return EspnScoreboardResponse(
          leagues = listOf(
            EspnLeagueDto(
              id = "777",
              name = "2025-26 UEFA Champions League - League Phase",
              slug = "all",
            ),
          ),
          events = listOf(
            EspnEventDto(
              id = "ev_noisy",
              uid = "",
              date = "2026-12-06T20:00Z",
              links = emptyList(),
              competitions = listOf(
                EspnCompetitionDto(
                  id = "ev_noisy",
                  status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                  competitors = listOf(
                    EspnCompetitorDto(
                      homeAway = "home",
                      team = EspnTeamDto(id = "127", displayName = "FC Schalke 04 (GER)"),
                    ),
                    EspnCompetitorDto(
                      homeAway = "away",
                      team = EspnTeamDto(id = "9991", displayName = "Hannover 96"),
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
      ) = EspnScoreboardResponse()

      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()

      override suspend fun getTeamSchedule(
        league: String,
        teamId: String,
        fixture: Boolean?,
      ): EspnTeamScheduleResponse {
        if (league != "ksa.1" || fixture == true) return EspnTeamScheduleResponse()
        return EspnTeamScheduleResponse(
          team = com.example.data.remote.EspnTeamScheduleHeaderDto(id = teamId, displayName = "Al-Hilal (KSA)"),
          events = listOf(
            EspnTeamScheduleEventDto(
              id = "ksa_1",
              date = "2026-12-06T17:00Z",
              league = EspnLeagueDto(id = "sau1", name = "Saudi Pro League 2025-26", slug = "sau.1"),
              competitions = listOf(
                EspnTeamScheduleCompetitionDto(
                  id = "ksa_1",
                  status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                  competitors = listOf(
                    EspnTeamScheduleCompetitorDto(
                      homeAway = "home",
                      team = EspnTeamDto(id = "1001", displayName = "Al-Hilal (KSA)"),
                    ),
                    EspnTeamScheduleCompetitorDto(
                      homeAway = "away",
                      team = EspnTeamDto(id = "1002", displayName = "Al Nassr FC (KSA)"),
                    ),
                  ),
                ),
              ),
            ),
          ),
        )
      }

      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val dayMatches = repo.getMatchesForDate(MatchDay(2026, 12, 6)).getOrThrow()
    assertEquals(1, dayMatches.size)
    val match = dayMatches.first()
    assertEquals("uefa.champions", match.leagueSlug)
    assertEquals("دوري أبطال أوروبا", match.leagueArabicName)
    assertEquals("شالكه", match.homeTeam.arabicName)
    assertEquals("هانوفر", match.awayTeam.arabicName)
    assertFalse(digitsRegex.containsMatchIn(match.leagueArabicName))
    assertFalse(digitsRegex.containsMatchIn(match.homeTeam.arabicName))
    assertFalse(digitsRegex.containsMatchIn(match.awayTeam.arabicName))

    val teamSchedule = repo.getTeamSeasonMatches(
      teamId = "1001",
      hintLeagueSlug = "sau.1",
      teamArabicName = "Al-Hilal (KSA)",
      teamLogoUrl = null,
    ).getOrThrow()
    assertEquals("الهلال", teamSchedule.teamArabicName)
    assertEquals(listOf("ksa.1"), teamSchedule.competitions.map { it.slug })
    assertEquals("دوري روشن السعودي", teamSchedule.competitions.first().arabicName)
  }

  @Test
  fun `getLeagueSeasonMatches loads uefa champions via YYYYMMDD date range and calendar day fallback when YYYYMM returns 400`() = runTest {
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()

      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ): EspnScoreboardResponse {
        val leagueDto = EspnLeagueDto(
          id = "2",
          name = "UEFA Champions League",
          slug = "uefa.champions",
          calendarStartDate = "2026-09-01T00:00Z",
          calendarEndDate = "2027-05-31T23:59Z",
          season = EspnLeagueSeasonDto(
            year = 2026,
            startDate = "2026-09-15T00:00Z",
            endDate = "2027-01-29T23:59Z",
            displayName = "2026-27 UEFA Champions League",
          ),
          calendar = listOf(
            "2026-12-09T20:00Z",
            "2027-03-10T20:00Z",
          ),
        )
        // Simulate real ESPN API: 6-digit YYYYMM returns HTTP 400 Invalid Date
        if (dates != null && Regex("^\\d{6}$").matches(dates)) {
          val body = """{"code":400,"message":"Invalid date"}""".toResponseBody("application/json".toMediaTypeOrNull())
          throw HttpException(Response.error<EspnScoreboardResponse>(400, body))
        }
        return when (dates) {
          null -> EspnScoreboardResponse(leagues = listOf(leagueDto), events = emptyList())
          "20261201-20261231" -> EspnScoreboardResponse(
            leagues = listOf(leagueDto),
            events = listOf(
              EspnEventDto(
                id = "ucl_group_1",
                date = "2026-12-09T20:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "ucl_group_1",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "159", displayName = "Bayern Munich")),
                    ),
                  ),
                ),
              ),
            ),
          )
          // Match in knockout month beyond narrower season.endDate, still inside calendarEndDate
          "20270301-20270331" -> EspnScoreboardResponse(
            leagues = listOf(leagueDto),
            events = listOf(
              EspnEventDto(
                id = "ucl_ko_1",
                date = "2027-03-10T20:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "ucl_ko_1",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "83", displayName = "Barcelona")),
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

    val repo = FootballRepository(api = api, scores365Api = null)
    val schedule = repo.getLeagueSeasonMatches("uefa.champions").getOrThrow()
    assertEquals("uefa.champions", schedule.leagueSlug)
    assertEquals("دوري أبطال أوروبا", schedule.leagueArabicName)
    assertEquals(listOf("ucl_group_1", "ucl_ko_1"), schedule.matches.map { it.id })

    // Also verify calendar day (YYYYMMDD) fallback when date ranges return empty
    val dayOnlyApi = object : EspnSoccerApi by api {
      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ): EspnScoreboardResponse {
        val base = api.getLeagueScoreboard(league, null, null)
        return when (dates) {
          null -> base
          "20261209" -> api.getLeagueScoreboard(league, "20261201-20261231", limit)
          else -> EspnScoreboardResponse(leagues = base.leagues, events = emptyList())
        }
      }
    }
    val dayOnlyRepo = FootballRepository(api = dayOnlyApi, scores365Api = null)
    val daySchedule = dayOnlyRepo.getLeagueSeasonMatches("uefa.champions").getOrThrow()
    assertEquals(listOf("ucl_group_1"), daySchedule.matches.map { it.id })
  }

  @Test
  fun `getMatchesForDate separates uefa champions from generic all header and separates distinct unmapped competitions`() = runTest {
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        return when (league) {
          "all" -> EspnScoreboardResponse(
            leagues = listOf(
              EspnLeagueDto(id = "46", name = "Soccer", slug = "all"),
            ),
            events = listOf(
              // All feed omits league details for UCL match (id 46 + league-phase)
              EspnEventDto(
                id = "ucl_in_all",
                uid = "s:600~l:46~e:ucl_in_all",
                date = "2026-12-08T20:00Z",
                season = EspnSeasonDto(slug = "league-phase"),
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "ucl_in_all",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "359", displayName = "Arsenal")),
                    ),
                  ),
                ),
              ),
              // Standings link pattern for Europa League
              EspnEventDto(
                id = "uel_standings_link",
                date = "2026-12-08T17:45Z",
                links = listOf(
                  EspnLinkDto(href = "https://www.espn.com/soccer/standings/_/league/uefa.europa"),
                ),
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "uel_standings_link",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "110", displayName = "AS Roma")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "111", displayName = "Lazio")),
                    ),
                  ),
                ),
              ),
              // Unknown competition 1 resolved via summary fallback
              EspnEventDto(
                id = "unk_greek_1",
                uid = "s:600~l:99901~e:unk_greek_1",
                date = "2026-12-08T15:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "unk_greek_1",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "5001", displayName = "Olympiacos")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "5002", displayName = "AEK Athens")),
                    ),
                  ),
                ),
              ),
              // Unknown competition 2 with no summary available: must keep distinct slug espn.99902
              EspnEventDto(
                id = "unk_other_2",
                uid = "s:600~l:99902~e:unk_other_2",
                date = "2026-12-08T16:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "unk_other_2",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "5003", displayName = "Panathinaikos")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "5004", displayName = "PAOK")),
                    ),
                  ),
                ),
              ),
            ),
          )
          "uefa.champions" -> EspnScoreboardResponse(
            leagues = listOf(
              EspnLeagueDto(id = "2", name = "UEFA Champions League", slug = "uefa.champions"),
            ),
            events = listOf(
              EspnEventDto(
                id = "ucl_in_all",
                uid = "s:600~l:2~e:ucl_in_all",
                date = "2026-12-08T20:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "ucl_in_all",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "359", displayName = "Arsenal")),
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

      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        if (eventId == "unk_greek_1") {
          return EspnMatchSummaryResponse(
            header = EspnSummaryHeaderDto(
              id = eventId,
              league = EspnLeagueDto(id = "99901", name = "Greek Super League", slug = "gre.1"),
            ),
          )
        }
        return EspnMatchSummaryResponse()
      }

      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val matches = repo.getMatchesForDate(MatchDay(2026, 12, 8)).getOrThrow()

    val ucl = matches.first { it.id == "ucl_in_all" }
    assertEquals("uefa.champions", ucl.leagueSlug)
    assertEquals("دوري أبطال أوروبا", ucl.leagueArabicName)

    val uel = matches.first { it.id == "uel_standings_link" }
    assertEquals("uefa.europa", uel.leagueSlug)
    assertEquals("الدوري الأوروبي", uel.leagueArabicName)

    val greek = matches.first { it.id == "unk_greek_1" }
    assertEquals("gre.1", greek.leagueSlug)
    assertEquals("الدوري اليوناني", greek.leagueArabicName)

    val other = matches.first { it.id == "unk_other_2" }
    assertEquals("espn.99902", other.leagueSlug)
    assertNotEquals(greek.leagueSlug, other.leagueSlug)
    assertFalse(other.leagueArabicName.contains("اسبن"))
    assertFalse(other.leagueArabicName.contains("ايسبن"))
    assertTrue(matches.none { it.leagueSlug == "all" })
  }

  @Test
  fun `coalesces concurrent all scoreboard requests and avoids tracked storm for distinct minor espn ids`() = runTest {
    val scoreboardCalls = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicInteger>()
    val summaryCalls = java.util.concurrent.atomic.AtomicInteger(0)

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        scoreboardCalls.computeIfAbsent("$league|$dates") { java.util.concurrent.atomic.AtomicInteger(0) }.incrementAndGet()
        delay(40)
        if (league != "all") return EspnScoreboardResponse()
        return EspnScoreboardResponse(
          leagues = listOf(EspnLeagueDto(id = "46", name = "Soccer", slug = "all")),
          events = listOf(
            EspnEventDto(
              id = "efl_champ",
              uid = "s:600~l:3914~e:efl_champ",
              date = "2026-12-08T19:45Z",
              competitions = listOf(
                EspnCompetitionDto(
                  id = "efl_champ",
                  status = EspnStatusDto(displayClock = "22'", type = EspnStatusTypeDto(state = "in", completed = false)),
                  competitors = listOf(
                    EspnCompetitorDto(homeAway = "home", score = "1", team = EspnTeamDto(id = "201", displayName = "Norwich City")),
                    EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "202", displayName = "Blackburn Rovers")),
                  ),
                ),
              ),
            ),
            EspnEventDto(
              id = "minor_league_ev",
              uid = "s:600~l:77788~e:minor_league_ev",
              date = "2026-12-08T19:00Z",
              competitions = listOf(
                EspnCompetitionDto(
                  id = "minor_league_ev",
                  status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                  competitors = listOf(
                    EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "203", displayName = "Club One")),
                    EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "204", displayName = "Club Two")),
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
      ) = EspnScoreboardResponse()

      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        summaryCalls.incrementAndGet()
        return EspnMatchSummaryResponse()
      }

      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null)
    val today = MatchDay(2026, 12, 8)
    var prelimCount = 0

    coroutineScope {
      val dayDeferred = async {
        repo.getMatchesForDate(
          day = today,
          forceRefresh = false,
          onPreliminaryMatches = { prelim -> prelimCount = prelim.size },
        )
      }
      val liveDeferred = async {
        repo.getLiveMatches(forceRefresh = false, referenceToday = today)
      }
      val dayMatches = dayDeferred.await().getOrThrow()
      val liveMatches = liveDeferred.await().getOrThrow()

      assertEquals(2, prelimCount)
      assertEquals("eng.2", dayMatches.first { it.id == "efl_champ" }.leagueSlug)
      assertEquals(1, liveMatches.size)
      assertEquals("efl_champ", liveMatches.first().id)
    }

    // Both getMatchesForDate(today) and getLiveMatches(today) shared the single all|20261208 HTTP call
    assertEquals(1, scoreboardCalls["all|20261208"]?.get())
    // Zero tracked league fallback calls were fired since all returned <90 events without orphan "all" slugs
    assertTrue(scoreboardCalls.keys.none { !it.startsWith("all|") })

    // Repeated forceRefresh reuses probedEmptyEspnLeagues cache and does not re-hit summary
    val countAfterFirst = summaryCalls.get()
    assertEquals(1, countAfterFirst)
    repo.getMatchesForDate(day = today, forceRefresh = true).getOrThrow()
    assertEquals(1, summaryCalls.get())
  }

  @Test
  fun `caches schedules, standings, team schedule, and match detail in session and erases all via clearSessionCache`() = runTest {
    val today = MatchDay(2026, 12, 8)
    val todayParam = today.toApiDateParam()

    val onlineApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        if (league != "all" || dates != todayParam) return EspnScoreboardResponse()
        return EspnScoreboardResponse(
          leagues = listOf(EspnLeagueDto(id = "740", name = "LaLiga", slug = "esp.1")),
          events = listOf(
            EspnEventDto(
              id = "m_session",
              uid = "s:600~l:740~e:m_session",
              date = "2026-12-08T19:00Z",
              competitions = listOf(
                EspnCompetitionDto(
                  id = "m_session",
                  status = EspnStatusDto(displayClock = "55'", type = EspnStatusTypeDto(state = "in", completed = false)),
                  competitors = listOf(
                    EspnCompetitorDto(homeAway = "home", score = "2", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                    EspnCompetitorDto(homeAway = "away", score = "1", team = EspnTeamDto(id = "83", displayName = "Barcelona")),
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
      ): EspnScoreboardResponse {
        if (league == "esp.1" && dates == null) {
          return getScoreboard("all", todayParam)
        }
        return EspnScoreboardResponse()
      }

      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        return EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            league = EspnLeagueDto(id = "740", name = "LaLiga", slug = "esp.1"),
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = "2026-12-08T19:00Z",
                status = EspnStatusDto(displayClock = "55'", type = EspnStatusTypeDto(state = "in", completed = false)),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", score = "2", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                  EspnCompetitorDto(homeAway = "away", score = "1", team = EspnTeamDto(id = "83", displayName = "Barcelona")),
                ),
              ),
            ),
          ),
          gameInfo = EspnGameInfoDto(attendance = 81000),
        )
      }

      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?): EspnTeamScheduleResponse {
        if (league != "all" || fixture == true) return EspnTeamScheduleResponse()
        return EspnTeamScheduleResponse(
          events = listOf(
            EspnTeamScheduleEventDto(
              id = "m_session",
              date = "2026-12-08T19:00Z",
              league = EspnLeagueDto(id = "740", name = "LaLiga", slug = "esp.1"),
              competitions = listOf(
                EspnTeamScheduleCompetitionDto(
                  id = "m_session",
                  status = EspnStatusDto(type = EspnStatusTypeDto(state = "post", completed = true)),
                  competitors = listOf(
                    EspnTeamScheduleCompetitorDto(homeAway = "home", score = EspnScheduleScoreDto(2), team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                    EspnTeamScheduleCompetitorDto(homeAway = "away", score = EspnScheduleScoreDto(1), team = EspnTeamDto(id = "83", displayName = "Barcelona")),
                  ),
                ),
              ),
            ),
          ),
        )
      }

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse {
        return EspnStandingsResponse(
          name = "LaLiga",
          children = listOf(
            EspnStandingsChildDto(
              name = "Table",
              standings = EspnStandingsTableDto(
                entries = listOf(
                  EspnStandingsEntryDto(
                    team = EspnTeamDto(id = "86", displayName = "Real Madrid"),
                    stats = listOf(EspnStandingsStatDto(name = "rank", value = 1.0), EspnStandingsStatDto(name = "points", value = 40.0)),
                  ),
                ),
              ),
            ),
          ),
        )
      }
    }

    val repo = FootballRepository(api = onlineApi, scores365Api = null, enableLaunchCacheWarming = true)
    assertTrue(repo.shouldWarmUpOnLaunch)
    repo.getMatchesForDate(today).getOrThrow()
    repo.getLiveMatches(referenceToday = today).getOrThrow()
    repo.getLeagueStandings("esp.1").getOrThrow()
    repo.getLeagueSeasonMatches("esp.1").getOrThrow()
    repo.getTeamSeasonMatches("86", hintLeagueSlug = "esp.1").getOrThrow()
    repo.getMatchDetail("esp.1", "m_session").getOrThrow()

    assertEquals(1, repo.getCachedMatchesForDate(today)?.size)
    assertEquals(1, repo.getCachedLiveMatches()?.size)
    assertEquals("esp.1", repo.getCachedLeagueStandings("esp.1")?.leagueSlug)
    assertEquals(1, repo.getCachedLeagueSeason("esp.1")?.matches?.size)
    assertEquals(1, repo.getCachedTeamSeason("86")?.matches?.size)
    assertEquals("81,000", repo.getCachedMatchDetail("m_session")?.attendance)

    // Simulate closing the app: every in-session cache is completely erased
    repo.clearSessionCache()

    assertEquals(null, repo.getCachedMatchesForDate(today))
    assertEquals(null, repo.getCachedLiveMatches())
    assertEquals(null, repo.getCachedLeagueStandings("esp.1"))
    assertEquals(null, repo.getCachedLeagueSeason("esp.1"))
    assertEquals(null, repo.getCachedTeamSeason("86"))
    assertEquals(null, repo.getCachedMatchDetail("m_session"))
    assertEquals(null, repo.getCachedMatch("m_session"))
    assertFalse(repo.isDateCacheFresh(today))
    assertFalse(repo.isLiveCacheFresh())
    assertFalse(repo.isLeagueStandingsFresh("esp.1"))
    assertFalse(repo.isLeagueSeasonFresh("esp.1"))
    assertFalse(repo.isTeamSeasonFresh("86"))
    assertFalse(repo.isMatchDetailFresh("m_session"))
  }

  @Test
  fun `warmUpCacheOnLaunch pre-caches adjacent days, standings, and league seasons in active session and clears on close`() = runTest {
    val today = MatchDay(2026, 12, 8)
    val yesterdayParam = today.plusDays(-1).toApiDateParam()
    val tomorrowParam = today.plusDays(1).toApiDateParam()

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        if (league != "all") return EspnScoreboardResponse()
        val id = when (dates) {
          yesterdayParam -> "m_yesterday"
          tomorrowParam -> "m_tomorrow"
          else -> return EspnScoreboardResponse()
        }
        return EspnScoreboardResponse(
          leagues = listOf(EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1")),
          events = listOf(
            EspnEventDto(
              id = id,
              date = "2026-12-08T19:00Z",
              competitions = listOf(
                EspnCompetitionDto(
                  id = id,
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

      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ): EspnScoreboardResponse {
        if (league == "eng.1" && dates == null) {
          return getScoreboard("all", tomorrowParam)
        }
        return EspnScoreboardResponse()
      }

      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse {
        if (league != "eng.1") return EspnStandingsResponse()
        return EspnStandingsResponse(
          name = "Premier League",
          children = listOf(
            EspnStandingsChildDto(
              name = "Table",
              standings = EspnStandingsTableDto(
                entries = listOf(
                  EspnStandingsEntryDto(
                    team = EspnTeamDto(id = "359", displayName = "Arsenal"),
                    stats = listOf(EspnStandingsStatDto(name = "rank", value = 1.0), EspnStandingsStatDto(name = "points", value = 36.0)),
                  ),
                ),
              ),
            ),
          ),
        )
      }
    }

    val repo = FootballRepository(api = api, scores365Api = null, enableLaunchCacheWarming = true)
    repo.warmUpCacheOnLaunch(
      referenceToday = today,
      preferredLeagueSlugs = listOf("eng.1"),
    )

    assertEquals("m_yesterday", repo.getCachedMatchesForDate(today.plusDays(-1))?.single()?.id)
    assertEquals("m_tomorrow", repo.getCachedMatchesForDate(today.plusDays(1))?.single()?.id)
    assertEquals("eng.1", repo.getCachedLeagueStandings("eng.1")?.leagueSlug)
    assertEquals(1, repo.getCachedLeagueSeason("eng.1")?.matches?.size)

    repo.clearSessionCache()

    assertEquals(null, repo.getCachedMatchesForDate(today.plusDays(-1)))
    assertEquals(null, repo.getCachedMatchesForDate(today.plusDays(1)))
    assertEquals(null, repo.getCachedLeagueStandings("eng.1"))
    assertEquals(null, repo.getCachedLeagueSeason("eng.1"))
  }

  @Test
  fun `getLeagueSeasonMatches fetches upcoming matches even when base scoreboard has past matches and calendar omits future`() = runTest {
    val isoFmt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", java.util.Locale.US).apply {
      timeZone = java.util.TimeZone.getTimeZone("UTC")
    }
    val nowMs = System.currentTimeMillis()
    val pastIso = isoFmt.format(java.util.Date(nowMs - 3L * 24 * 60 * 60_000L))
    val futureIso = isoFmt.format(java.util.Date(nowMs + 5L * 24 * 60 * 60_000L))
    val todayYmd = MatchDay.today().toApiDateParam()
    val todayIso = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
      timeZone = java.util.TimeZone.getTimeZone("UTC")
    }.format(java.util.Date(nowMs))

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()

      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ): EspnScoreboardResponse {
        if (league != "ksa.1") return EspnScoreboardResponse()
        if (dates == null) {
          // Base response returns a past match + a calendar whose endDate is today (no future dates listed)
          return EspnScoreboardResponse(
            leagues = listOf(
              EspnLeagueDto(
                id = "2488",
                name = "Saudi Pro League",
                slug = "ksa.1",
                calendarStartDate = pastIso,
                calendarEndDate = todayIso,
                calendar = listOf(pastIso),
              ),
            ),
            events = listOf(
              EspnEventDto(
                id = "ksa_past",
                date = pastIso,
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "ksa_past",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "post", completed = true)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", score = "2", team = EspnTeamDto(id = "9001", displayName = "Al Hilal")),
                      EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "9002", displayName = "Al Nassr")),
                    ),
                  ),
                ),
              ),
            ),
          )
        }
        // Pass 3 upcoming window (starts with todayYmd + "-") returns the upcoming fixture
        if (dates.startsWith("$todayYmd-")) {
          return EspnScoreboardResponse(
            leagues = listOf(EspnLeagueDto(id = "2488", name = "Saudi Pro League", slug = "ksa.1")),
            events = listOf(
              EspnEventDto(
                id = "ksa_upcoming",
                date = futureIso,
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "ksa_upcoming",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "9001", displayName = "Al Hilal")),
                      EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "9003", displayName = "Al Ittihad")),
                    ),
                  ),
                ),
              ),
            ),
          )
        }
        return EspnScoreboardResponse()
      }

      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null, enableLaunchCacheWarming = false)
    val schedule = repo.getLeagueSeasonMatches("ksa.1").getOrThrow()

    assertTrue(schedule.matches.any { it.id == "ksa_past" && it.status == MatchStatus.FINISHED })
    assertTrue(schedule.matches.any { it.id == "ksa_upcoming" && it.status == MatchStatus.UPCOMING })
  }

  @Test
  fun `getTeamSeasonMatches falls back to hintLeagueSlug fixture schedule when all-leagues has no upcoming fixtures`() = runTest {
    val isoFmt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", java.util.Locale.US).apply {
      timeZone = java.util.TimeZone.getTimeZone("UTC")
    }
    val nowMs = System.currentTimeMillis()
    val pastIso = isoFmt.format(java.util.Date(nowMs - 4L * 24 * 60 * 60_000L))
    val futureIso = isoFmt.format(java.util.Date(nowMs + 4L * 24 * 60 * 60_000L))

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
        if (league == "all" && fixture == null) {
          return EspnTeamScheduleResponse(
            team = EspnTeamScheduleHeaderDto(id = teamId, displayName = "Real Madrid"),
            events = listOf(
              EspnTeamScheduleEventDto(
                id = "rm_past",
                date = pastIso,
                competitions = listOf(
                  EspnTeamScheduleCompetitionDto(
                    id = "rm_past",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "post", completed = true)),
                    competitors = listOf(
                      EspnTeamScheduleCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                      EspnTeamScheduleCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "83", displayName = "Barcelona")),
                    ),
                  ),
                ),
              ),
            ),
          )
        }
        if (league == "esp.1" && fixture == true) {
          return EspnTeamScheduleResponse(
            team = EspnTeamScheduleHeaderDto(id = teamId, displayName = "Real Madrid"),
            events = listOf(
              EspnTeamScheduleEventDto(
                id = "rm_future",
                date = futureIso,
                competitions = listOf(
                  EspnTeamScheduleCompetitionDto(
                    id = "rm_future",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                    competitors = listOf(
                      EspnTeamScheduleCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                      EspnTeamScheduleCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "1068", displayName = "Sevilla")),
                    ),
                  ),
                ),
              ),
            ),
          )
        }
        return EspnTeamScheduleResponse()
      }
    }

    val repo = FootballRepository(api = api, scores365Api = null, enableLaunchCacheWarming = false)
    val teamSchedule = repo.getTeamSeasonMatches("86", hintLeagueSlug = "esp.1").getOrThrow()

    assertTrue(teamSchedule.matches.any { it.id == "rm_past" && it.status == MatchStatus.FINISHED })
    assertTrue(teamSchedule.matches.any { it.id == "rm_future" && it.status == MatchStatus.UPCOMING })
  }

  @Test
  fun `warmUpCacheOnLaunch syncs 365Scores competition logos for leagues without static espnId`() = runTest {
    LeagueCatalog.clearLearnedLogosForTesting()
    try {
      val s365Api = object : Scores365Api {
        override suspend fun getGamesForDate(startDate: String, endDate: String) = Scores365AllScoresResponse()
        override suspend fun getGameDetails(gameId: Long) = Scores365GameDetailResponse()
        override suspend fun getCompetitions() = Scores365CompetitionsResponse(
          competitions = listOf(
            Scores365CompetitionDto(
              id = 573,
              name = "CAF Champions League",
              nameForURL = "caf-champions-league",
              imageVersion = 4,
            ),
          ),
        )
      }

      val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = s365Api, enableLaunchCacheWarming = false)
      repo.warmUpCacheOnLaunch(referenceToday = MatchDay(2026, 12, 8), preferredLeagueSlugs = emptyList())

      val logoUrl = LeagueCatalog.fallbackLeagueLogoUrl("caf.champions")
      assertTrue(logoUrl?.contains("Competitions/573") == true)
      val attempts = buildLeagueLogoAttemptUrls(logoUrl = null, leagueSlug = "caf.champions")
      assertTrue(attempts.any { it.contains("imagecache.365scores.com") && it.contains("Competitions/573") })
    } finally {
      LeagueCatalog.clearLearnedLogosForTesting()
    }
  }

  @Test
  fun `getMatchDetail reports probable lineup before kickoff then switches to official and adjusts TTL`() = runTest {
    val nowMs = System.currentTimeMillis()
    val kickoffSoonMs = nowMs + 45 * 60_000L // 45 minutes before kickoff (< 75 min window)
    val kickoffIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", java.util.Locale.US).apply {
      timeZone = java.util.TimeZone.getTimeZone("UTC")
    }.format(java.util.Date(kickoffSoonMs))
    val s365DateFmt = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.US).apply {
      timeZone = MatchDay.MAKKAH_TIMEZONE
    }.format(java.util.Date(kickoffSoonMs))

    var isOfficialNow = false

    val espnApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()

      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        return EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = kickoffIso,
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                  EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "83", displayName = "Barcelona")),
                ),
              ),
            ),
          ),
          rosters = if (!isOfficialNow) {
            emptyList()
          } else {
            listOf(
              EspnRosterDto(
                homeAway = "home",
                team = EspnTeamDto(id = "86", displayName = "Real Madrid"),
                roster = listOf(
                  EspnRosterEntryDto(
                    starter = true,
                    active = true,
                    jersey = "1",
                    athlete = EspnAthleteDto(id = "101", displayName = "Thibaut Courtois"),
                    position = EspnPositionDto(abbreviation = "GK", displayName = "Goalkeeper"),
                  ),
                ),
              ),
              EspnRosterDto(
                homeAway = "away",
                team = EspnTeamDto(id = "83", displayName = "Barcelona"),
                roster = listOf(
                  EspnRosterEntryDto(
                    starter = true,
                    active = true,
                    jersey = "9",
                    athlete = EspnAthleteDto(id = "102", displayName = "Robert Lewandowski"),
                    position = EspnPositionDto(abbreviation = "FW", displayName = "Forward"),
                  ),
                ),
              ),
            )
          },
        )
      }
    }

    val s365Api = object : Scores365Api {
      override suspend fun getGamesForDate(startDate: String, endDate: String): Scores365AllScoresResponse {
        if (startDate != s365DateFmt) return Scores365AllScoresResponse()
        return Scores365AllScoresResponse(
          games = listOf(
            Scores365GameSummaryDto(
              id = 7771L,
              homeCompetitor = Scores365CompetitorDto(id = 1L, name = "ريال مدريد", nameForURL = "real-madrid"),
              awayCompetitor = Scores365CompetitorDto(id = 2L, name = "برشلونة", nameForURL = "barcelona"),
            ),
          ),
        )
      }

      override suspend fun getGameDetails(gameId: Long): Scores365GameDetailResponse {
        return Scores365GameDetailResponse(
          game = Scores365GameDetailDto(
            id = gameId,
            homeCompetitor = Scores365CompetitorDto(
              id = 1L,
              name = "ريال مدريد",
              nameForURL = "real-madrid",
              lineups = Scores365LineupsDto(
                status = if (isOfficialNow) "Confirmed" else "Probable",
                formation = "4-3-3",
                members = listOf(
                  Scores365LineupMemberDto(id = 10L, status = 1, position = Scores365PositionDto(shortName = "GK")),
                ),
              ),
            ),
            awayCompetitor = Scores365CompetitorDto(
              id = 2L,
              name = "برشلونة",
              nameForURL = "barcelona",
              lineups = Scores365LineupsDto(
                status = if (isOfficialNow) "Confirmed" else "Probable",
                formation = "4-2-3-1",
                members = listOf(
                  Scores365LineupMemberDto(id = 20L, status = 1, position = Scores365PositionDto(shortName = "FW")),
                ),
              ),
            ),
            members = listOf(
              Scores365RootMemberDto(id = 10L, name = "تيبو كورتوا", jerseyNumber = 1),
              Scores365RootMemberDto(id = 20L, name = "روبرت ليفاندوفسكي", jerseyNumber = 9),
            ),
          ),
        )
      }
    }

    val repo = FootballRepository(api = espnApi, scores365Api = s365Api, enableLaunchCacheWarming = false)
    val probableDetail = repo.getMatchDetail("esp.1", "m_el_clasico", forceRefresh = true).getOrThrow()

    assertEquals(LineupStatus.PROBABLE, probableDetail.lineupStatus)
    assertTrue(probableDetail.homeLineup.isNotEmpty())
    assertTrue(repo.recommendedDetailTtlMs(probableDetail, nowMs = nowMs) <= 30_000L)

    // Official lineup gets published
    isOfficialNow = true
    val officialDetail = repo.getMatchDetail("esp.1", "m_el_clasico", forceRefresh = true).getOrThrow()

    assertEquals(LineupStatus.OFFICIAL, officialDetail.lineupStatus)
    assertTrue(officialDetail.homeLineup.any { it.isStarter })
    assertTrue(repo.recommendedDetailTtlMs(officialDetail, nowMs = nowMs) >= 60_000L)
  }

  @Test
  fun `getLeagueSeasonMatches loads all monthly matches when base scoreboard returns only one upcoming match and YYYYMMDD ranges return 400`() = runTest {
    val isoFmt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", java.util.Locale.US).apply {
      timeZone = java.util.TimeZone.getTimeZone("UTC")
    }
    val ymFmt = java.text.SimpleDateFormat("yyyyMM", java.util.Locale.US).apply {
      timeZone = java.util.TimeZone.getTimeZone("UTC")
    }
    val nowMs = System.currentTimeMillis()
    val prevMonthMs = nowMs - 32L * 86_400_000L
    val nextMonthMs = nowMs + 32L * 86_400_000L
    val prevYm = ymFmt.format(java.util.Date(prevMonthMs))
    val currYm = ymFmt.format(java.util.Date(nowMs))
    val nextYm = ymFmt.format(java.util.Date(nextMonthMs))

    val baseMatchIso = isoFmt.format(java.util.Date(nowMs + 4L * 3_600_000L))
    val prevMatchIso = isoFmt.format(java.util.Date(prevMonthMs))
    val currSecondIso = isoFmt.format(java.util.Date(nowMs + 3L * 86_400_000L))
    val nextMatchIso = isoFmt.format(java.util.Date(nextMonthMs))

    val seasonStartIso = isoFmt.format(java.util.Date(prevMonthMs - 30L * 86_400_000L))
    val seasonEndIso = isoFmt.format(java.util.Date(nextMonthMs + 60L * 86_400_000L))

    fun makeEvent(id: String, dateIso: String, home: String, away: String, completed: Boolean): EspnEventDto {
      return EspnEventDto(
        id = id,
        date = dateIso,
        competitions = listOf(
          EspnCompetitionDto(
            id = id,
            status = EspnStatusDto(type = EspnStatusTypeDto(state = if (completed) "post" else "pre", completed = completed)),
            competitors = listOf(
              EspnCompetitorDto(homeAway = "home", score = if (completed) "2" else null, team = EspnTeamDto(id = "359", displayName = home)),
              EspnCompetitorDto(homeAway = "away", score = if (completed) "1" else null, team = EspnTeamDto(id = "363", displayName = away)),
            ),
          ),
        ),
      )
    }

    val leagueDto = EspnLeagueDto(
      id = "23",
      name = "English Premier League",
      slug = "eng.1",
      calendarStartDate = seasonStartIso,
      calendarEndDate = seasonEndIso,
    )

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()

      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ): EspnScoreboardResponse {
        if (league != "eng.1") return EspnScoreboardResponse()
        // Simulate real ESPN API rejecting YYYYMMDD-YYYYMMDD ranges with HTTP 400
        if (dates != null && dates.contains("-")) {
          val body = """{"code":400,"message":"Invalid date range"}""".toResponseBody("application/json".toMediaTypeOrNull())
          throw HttpException(Response.error<EspnScoreboardResponse>(400, body))
        }
        return when (dates) {
          null -> EspnScoreboardResponse(
            leagues = listOf(leagueDto),
            events = listOf(makeEvent("epl_today_only_1", baseMatchIso, "Arsenal", "Chelsea", completed = false)),
          )
          prevYm -> EspnScoreboardResponse(
            leagues = listOf(leagueDto),
            events = listOf(makeEvent("epl_prev_1", prevMatchIso, "Liverpool", "Everton", completed = true)),
          )
          currYm -> EspnScoreboardResponse(
            leagues = listOf(leagueDto),
            events = listOf(
              makeEvent("epl_today_only_1", baseMatchIso, "Arsenal", "Chelsea", completed = false),
              makeEvent("epl_curr_2", currSecondIso, "Manchester City", "Tottenham", completed = false),
            ),
          )
          nextYm -> EspnScoreboardResponse(
            leagues = listOf(leagueDto),
            events = listOf(makeEvent("epl_next_1", nextMatchIso, "Newcastle", "Aston Villa", completed = false)),
          )
          else -> EspnScoreboardResponse(leagues = listOf(leagueDto), events = emptyList())
        }
      }
    }

    val repo = FootballRepository(api = api, scores365Api = null, enableLaunchCacheWarming = false)
    val schedule = repo.getLeagueSeasonMatches("eng.1").getOrThrow()

    assertEquals(4, schedule.matches.size)
    assertTrue(schedule.matches.any { it.id == "epl_prev_1" })
    assertTrue(schedule.matches.any { it.id == "epl_today_only_1" })
    assertTrue(schedule.matches.any { it.id == "epl_curr_2" })
    assertTrue(schedule.matches.any { it.id == "epl_next_1" })
  }

  @Test
  fun `getLeagueSeasonMatches skips duplicate limit=null retry on HTTP 404 and emits Pass 1 preliminary matches`() = runTest {
    val calls = java.util.concurrent.CopyOnWriteArrayList<Pair<String?, Int?>>()
    val leagueDto = EspnLeagueDto(
      id = "23",
      name = "English Premier League",
      slug = "eng.1",
      calendar = listOf("2026-12-01T15:00Z"),
    )
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()

      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ): EspnScoreboardResponse {
        calls += dates to limit
        if (dates == "20261201-20261231") {
          val body = """{"code":404,"message":"Not found"}""".toResponseBody("application/json".toMediaTypeOrNull())
          throw HttpException(Response.error<EspnScoreboardResponse>(404, body))
        }
        return when (dates) {
          null -> EspnScoreboardResponse(
            leagues = listOf(leagueDto),
            events = emptyList(),
          )
          "202612" -> EspnScoreboardResponse(
            leagues = listOf(leagueDto),
            events = listOf(
              EspnEventDto(
                id = "past_match_dec",
                date = "2026-12-01T15:00Z",
                competitions = listOf(
                  EspnCompetitionDto(
                    id = "past_match_dec",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "post", completed = true)),
                    competitors = listOf(
                      EspnCompetitorDto(homeAway = "home", score = "1", team = EspnTeamDto(id = "359", displayName = "Arsenal")),
                      EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "363", displayName = "Chelsea")),
                    ),
                  ),
                ),
              ),
            ),
          )
          "20261201" -> {
            // Simulate a slow HTTP 404 on range fallback so only compactTry or range triggers 404 once
            EspnScoreboardResponse(leagues = listOf(leagueDto), events = emptyList())
          }
          else -> {
            val body = """{"code":404,"message":"Not found"}""".toResponseBody("application/json".toMediaTypeOrNull())
            throw HttpException(Response.error<EspnScoreboardResponse>(404, body))
          }
        }
      }
    }

    val preliminaryEmissions = mutableListOf<Int>()
    val repo = FootballRepository(api = api, scores365Api = null, enableLaunchCacheWarming = false)
    val result = repo.getLeagueSeasonMatches(
      leagueSlug = "eng.1",
      onPreliminarySchedule = { prelim -> preliminaryEmissions += prelim.matches.size },
    ).getOrThrow()

    assertEquals(1, result.matches.size)
    // Pass 1 found 1 finished match (base had 0) and Pass 2a/3 ran afterward -> preliminary emission fired!
    assertTrue(preliminaryEmissions.contains(1))
    // Each month/extra key that returned 404 on limit=200 should NOT be retried with limit=null
    val range404RetriesWithNull = calls.count { (dates, limit) ->
      dates == "20261201-20261231" && limit == null
    }
    assertEquals(0, range404RetriesWithNull)
  }

  @Test
  fun `getMatchDetail short-circuits on fresh cache and fast ISO parsing handles offsets and Makkah formatting`() = runTest {
    var summaryCallCount = 0
    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse(
        leagues = listOf(EspnLeagueDto(id = "740", name = "LaLiga", slug = "esp.1")),
        events = listOf(
          EspnEventDto(
            id = "iso_1",
            date = "2026-12-14T21:05:30+03:00",
            competitions = listOf(
              EspnCompetitionDto(
                id = "iso_1",
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                  EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "83", displayName = "Barcelona")),
                ),
              ),
            ),
          ),
          EspnEventDto(
            id = "iso_2",
            date = "2026-12-14T21:00:00.250Z",
            competitions = listOf(
              EspnCompetitionDto(
                id = "iso_2",
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "post", completed = true)),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", score = "2", team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                  EspnCompetitorDto(homeAway = "away", score = "1", team = EspnTeamDto(id = "83", displayName = "Barcelona")),
                ),
              ),
            ),
          ),
        ),
      )

      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()

      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        summaryCallCount++
        return EspnMatchSummaryResponse()
      }

      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    val repo = FootballRepository(api = api, scores365Api = null, enableLaunchCacheWarming = false)
    val matches = repo.getMatchesForDate(MatchDay(2026, 12, 14)).getOrThrow()
    val match1 = matches.first { it.id == "iso_1" }
    val match2 = matches.first { it.id == "iso_2" }
    // 21:05+03:00 is already 9:05 PM in Makkah (+03:00)
    assertEquals("9:05 مساءً", match1.kickoffTimeFormatted)
    // 21:00:00.250Z is 12:00 AM next day in Makkah (+03:00)
    assertEquals("12:00 صباحاً", match2.kickoffTimeFormatted)

    // Finished match detail stays cached for 30m: second non-forced call hits memory immediately
    repo.getMatchDetail("esp.1", "iso_2", forceRefresh = false).getOrThrow()
    assertEquals(1, summaryCallCount)
    repo.getMatchDetail("esp.1", "iso_2", forceRefresh = false).getOrThrow()
    assertEquals(1, summaryCallCount)
    repo.getMatchDetail("esp.1", "iso_2", forceRefresh = true).getOrThrow()
    assertEquals(2, summaryCallCount)
  }

  @Test
  fun `espnMoshi parses roster subbedIn and subbedOut when ESPN wraps them as objects`() {
    val json = """
      {
        "rosters": [
          {
            "homeAway": "home",
            "roster": [
              {
                "active": true,
                "starter": true,
                "jersey": "1",
                "subbedIn": { "didSub": false },
                "subbedOut": { "didSub": true },
                "athlete": { "id": "10", "displayName": "Test Keeper" }
              }
            ]
          }
        ]
      }
    """.trimIndent()
    val adapter = com.example.data.remote.NetworkModule.espnMoshi.adapter(EspnMatchSummaryResponse::class.java)
    val parsed = adapter.fromJson(json)
    val player = parsed?.rosters?.firstOrNull()?.roster?.firstOrNull()
    org.junit.Assert.assertNotNull(player)
    assertEquals(true, player?.active)
    assertEquals(true, player?.starter)
    assertEquals(false, player?.subbedIn)
    assertEquals(true, player?.subbedOut)
  }

  @Test
  fun `resolveLineupStatus keeps UPCOMING lineup PROBABLE when kickoff is more than 60 minutes away`() = runTest {
    val nowMs = System.currentTimeMillis()
    val kickoffFarMs = nowMs + 180 * 60_000L // 3 hours from now
    val kickoffIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", java.util.Locale.US).apply {
      timeZone = java.util.TimeZone.getTimeZone("UTC")
    }.format(java.util.Date(kickoffFarMs))

    val espnApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        return EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = kickoffIso,
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", completed = false)),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "363", displayName = "Chelsea")),
                  EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "362", displayName = "Aston Villa")),
                ),
              ),
            ),
          ),
          rosters = listOf(
            EspnRosterDto(
              homeAway = "home",
              team = EspnTeamDto(id = "363", displayName = "Chelsea"),
              roster = listOf(
                EspnRosterEntryDto(
                  active = true,
                  starter = true,
                  subbedIn = false,
                  subbedOut = false,
                  jersey = "1",
                  athlete = EspnAthleteDto(id = "1", displayName = "Keeper"),
                ),
              ),
            ),
          ),
        )
      }
    }

    val repo = FootballRepository(api = espnApi, scores365Api = null, enableLaunchCacheWarming = false)
    val detail = repo.getMatchDetail("eng.1", "far_kickoff", forceRefresh = true).getOrThrow()
    assertEquals(LineupStatus.PROBABLE, detail.lineupStatus)
    assertTrue(detail.homeLineup.isNotEmpty())
  }

  @Test
  fun `formatLiveClockWithSeconds formats regular time, stoppage time, and preserves status labels`() {
    val baseTeam = com.example.domain.model.TeamInfo("1", "A", "أ", "A", null, 1, false, null)
    val t0 = 1_000_000L
    val liveRegular = com.example.domain.model.MatchItem(
      id = "l1",
      leagueSlug = "eng.1",
      leagueName = "Premier League",
      leagueArabicName = "الدوري الإنجليزي",
      leagueLogoUrl = null,
      dateIso = "",
      epochMillis = 0L,
      kickoffTimeFormatted = "",
      status = com.example.domain.model.MatchStatus.LIVE,
      statusCode = "STATUS_FIRST_HALF",
      minuteDisplay = "23'",
      venueName = null,
      venueCity = null,
      homeTeam = baseTeam,
      awayTeam = baseTeam,
      liveClockSeconds = 23 * 60,
      clockFetchedAtMs = t0,
    )
    assertEquals("23:00", com.example.domain.model.formatLiveClockWithSeconds(liveRegular, t0))
    assertEquals("23:07", com.example.domain.model.formatLiveClockWithSeconds(liveRegular, t0 + 7_000L))
    assertEquals("24:05", com.example.domain.model.formatLiveClockWithSeconds(liveRegular, t0 + 65_000L))

    val liveStoppage = liveRegular.copy(minuteDisplay = "90'+3'", liveClockSeconds = null)
    assertEquals("90+3:12", com.example.domain.model.formatLiveClockWithSeconds(liveStoppage, t0 + 12_000L))

    val halfTime = liveRegular.copy(minuteDisplay = "استراحة")
    assertEquals("استراحة", com.example.domain.model.formatLiveClockWithSeconds(halfTime, t0 + 15_000L))
  }

  @Test
  fun `mergeMatchItem preserves fresher state and more specific league without overwriting valid fields`() {
    val repo = FootballRepository(
      api = object : EspnSoccerApi {
        override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
        override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
        override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
        override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
        override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
      },
      scores365Api = null,
      enableLaunchCacheWarming = false,
    )

    fun makeMatch(
      slug: String = "eng.1",
      leagueName: String = "Premier League",
      status: MatchStatus = MatchStatus.LIVE,
      homeScore: Int? = 1,
      awayScore: Int? = 0,
      homeWinner: Boolean = false,
      awayWinner: Boolean = false,
      minute: String = "40'",
      clockSec: Int? = 2400,
      clockFetchedAt: Long = 1000L,
      fetchedAtMs: Long = 1000L,
      venue: String? = "Anfield",
      logo: String? = "https://cdn.example/pl.png",
      homeLogo: String? = "https://cdn.example/h.png",
      events: List<MatchEvent> = emptyList(),
    ) = com.example.domain.model.MatchItem(
      id = "m_merge_1",
      leagueSlug = slug,
      leagueName = leagueName,
      leagueArabicName = if (slug == "all") "مباريات" else "الدوري الإنجليزي",
      leagueLogoUrl = logo,
      dateIso = "2026-12-21T17:00Z",
      epochMillis = 1_797_872_400_000L,
      kickoffTimeFormatted = "08:00 مساءً",
      status = status,
      statusCode = status.name,
      minuteDisplay = minute,
      venueName = venue,
      venueCity = "Liverpool",
      homeTeam = com.example.domain.model.TeamInfo("1", "Liverpool", "ليفربول", "LIV", homeLogo, homeScore, homeWinner, "10-2-1"),
      awayTeam = com.example.domain.model.TeamInfo("2", "Arsenal", "أرسنال", "ARS", "https://cdn.example/a.png", awayScore, awayWinner, "9-3-1"),
      keyEvents = events,
      liveClockSeconds = clockSec,
      clockFetchedAtMs = clockFetchedAt,
      fetchedAtMs = fetchedAtMs,
    )

    // 1. Older vs newer live data (same specificity): newer fetchedAtMs & clock win.
    val older = makeMatch(homeScore = 1, awayScore = 0, minute = "40'", clockSec = 2400, clockFetchedAt = 1000L, fetchedAtMs = 1000L)
    val newer = makeMatch(homeScore = 2, awayScore = 1, minute = "65'", clockSec = 3900, clockFetchedAt = 2000L, fetchedAtMs = 2000L)
    val mergedNewer = repo.mergeMatchItem(existing = older, incoming = newer)
    assertEquals(2, mergedNewer.homeTeam.score)
    assertEquals(1, mergedNewer.awayTeam.score)
    assertEquals("65'", mergedNewer.minuteDisplay)
    assertEquals(3900, mergedNewer.liveClockSeconds)

    // 2. Newer existing vs older incoming arriving later: older must NOT overwrite newer.
    val mergedNoRegress = repo.mergeMatchItem(existing = newer, incoming = older)
    assertEquals(2, mergedNoRegress.homeTeam.score)
    assertEquals("65'", mergedNoRegress.minuteDisplay)
    assertEquals(3900, mergedNoRegress.liveClockSeconds)

    // 3. Specific league vs generic league: keep specific league metadata.
    val genericLeague = makeMatch(slug = "all", leagueName = "all", logo = null)
    val specificLeague = makeMatch(slug = "eng.1", leagueName = "Premier League")
    val mergedLeague = repo.mergeMatchItem(existing = genericLeague, incoming = specificLeague)
    assertEquals("eng.1", mergedLeague.leagueSlug)
    assertEquals("الدوري الإنجليزي", mergedLeague.leagueArabicName)

    // 4. Conflict: specific league on OLDER record + generic league on FRESHER FINISHED record (explicit fetchedAtMs).
    val olderSpecific = makeMatch(slug = "eng.1", status = MatchStatus.LIVE, homeScore = 1, awayScore = 0, minute = "88'", clockFetchedAt = 1000L, fetchedAtMs = 1000L)
    val newerGeneric = makeMatch(slug = "all", leagueName = "all", status = MatchStatus.FINISHED, homeScore = 2, awayScore = 0, minute = "انتهت", clockSec = null, clockFetchedAt = 0L, fetchedAtMs = 2000L, logo = null)
    val mergedConflict = repo.mergeMatchItem(existing = olderSpecific, incoming = newerGeneric)
    assertEquals("eng.1", mergedConflict.leagueSlug)
    assertEquals("https://cdn.example/pl.png", mergedConflict.leagueLogoUrl)
    assertEquals(MatchStatus.FINISHED, mergedConflict.status)
    assertEquals(2, mergedConflict.homeTeam.score)
    assertEquals("انتهت", mergedConflict.minuteDisplay)

    // 5. Missing/null fields in newer response must preserve existing valid fields and atomic complete score.
    val withMetadata = makeMatch(venue = "Anfield", homeLogo = "https://cdn.example/h.png", clockSec = 2400, clockFetchedAt = 1000L, fetchedAtMs = 1000L)
    val incompleteNewer = makeMatch(venue = null, homeLogo = null, homeScore = null, awayScore = null, clockSec = 3000, clockFetchedAt = 2000L, fetchedAtMs = 2000L, minute = "50'")
    val mergedPreserved = repo.mergeMatchItem(existing = withMetadata, incoming = incompleteNewer)
    assertEquals("50'", mergedPreserved.minuteDisplay)
    assertEquals("Anfield", mergedPreserved.venueName)
    assertEquals("https://cdn.example/h.png", mergedPreserved.homeTeam.logoUrl)
    assertEquals(1, mergedPreserved.homeTeam.score)
    assertEquals(0, mergedPreserved.awayTeam.score)

    // 6. Equal freshness signals: existing stays unchanged (arrival order ignored).
    val first = makeMatch(homeScore = 1, awayScore = 0, minute = "50'", clockSec = 3000, clockFetchedAt = 2000L, fetchedAtMs = 2000L)
    val second = makeMatch(homeScore = 1, awayScore = 1, minute = "50'", clockSec = 3000, clockFetchedAt = 2000L, fetchedAtMs = 2000L)
    val mergedEqual = repo.mergeMatchItem(existing = first, incoming = second)
    assertEquals(first, mergedEqual)

    // 7. Old FINISHED vs newer FINISHED with score correction (VAR overturn).
    val oldFin = makeMatch(status = MatchStatus.FINISHED, homeScore = 2, awayScore = 1, homeWinner = true, minute = "انتهت", clockSec = null, clockFetchedAt = 0L, fetchedAtMs = 1000L)
    val newFin = makeMatch(status = MatchStatus.FINISHED, homeScore = 1, awayScore = 1, homeWinner = false, minute = "انتهت", clockSec = null, clockFetchedAt = 0L, fetchedAtMs = 2000L)
    val mergedFin = repo.mergeMatchItem(existing = oldFin, incoming = newFin)
    assertEquals(1, mergedFin.homeTeam.score)
    assertEquals(1, mergedFin.awayTeam.score)
    assertFalse(mergedFin.homeTeam.isWinner)

    // 8. Old FINISHED vs newer LIVE with reliable timestamp: FINISHED must NOT beat fresher LIVE.
    val staleFin = makeMatch(status = MatchStatus.FINISHED, homeScore = 2, awayScore = 1, minute = "انتهت", clockSec = null, clockFetchedAt = 0L, fetchedAtMs = 1000L)
    val fresherLive = makeMatch(status = MatchStatus.LIVE, homeScore = 2, awayScore = 2, minute = "90+4'", clockSec = 5640, clockFetchedAt = 2500L, fetchedAtMs = 2500L)
    val mergedFinToLive = repo.mergeMatchItem(existing = staleFin, incoming = fresherLive)
    assertEquals(MatchStatus.LIVE, mergedFinToLive.status)
    assertEquals(2, mergedFinToLive.homeTeam.score)
    assertEquals(2, mergedFinToLive.awayTeam.score)

    // 9. POSTPONED vs newer rescheduled UPCOMING (must clear stale score and switch status).
    val postponed = makeMatch(status = MatchStatus.POSTPONED, homeScore = null, awayScore = null, minute = "مؤجلة", clockSec = null, clockFetchedAt = 0L, fetchedAtMs = 1000L)
    val rescheduled = makeMatch(status = MatchStatus.UPCOMING, homeScore = null, awayScore = null, minute = "09:00 مساءً", clockSec = null, clockFetchedAt = 0L, fetchedAtMs = 2000L)
    val mergedRescheduled = repo.mergeMatchItem(existing = postponed, incoming = rescheduled)
    assertEquals(MatchStatus.UPCOMING, mergedRescheduled.status)
    assertEquals(null, mergedRescheduled.homeTeam.score)
    assertEquals(null, mergedRescheduled.awayTeam.score)

    // 10. LIVE vs newer POSTPONED with reliable timestamp (must switch and clear score).
    val liveWithScore = makeMatch(status = MatchStatus.LIVE, homeScore = 1, awayScore = 0, minute = "15'", clockSec = 900, clockFetchedAt = 1000L, fetchedAtMs = 1000L)
    val newerPostponed = makeMatch(status = MatchStatus.POSTPONED, homeScore = null, awayScore = null, minute = "مؤجلة", clockSec = null, clockFetchedAt = 0L, fetchedAtMs = 2000L)
    val mergedLiveToPostponed = repo.mergeMatchItem(existing = liveWithScore, incoming = newerPostponed)
    assertEquals(MatchStatus.POSTPONED, mergedLiveToPostponed.status)
    assertEquals(null, mergedLiveToPostponed.homeTeam.score)
    assertEquals(null, mergedLiveToPostponed.awayTeam.score)

    // 11. Newer update with clock rolled back (e.g., referee clock adjustment 46' -> 45').
    val beforeRollback = makeMatch(status = MatchStatus.LIVE, minute = "46'", clockSec = 2760, clockFetchedAt = 1000L, fetchedAtMs = 1000L)
    val afterRollback = makeMatch(status = MatchStatus.LIVE, minute = "45'", clockSec = 2700, clockFetchedAt = 2000L, fetchedAtMs = 2000L)
    val mergedRollback = repo.mergeMatchItem(existing = beforeRollback, incoming = afterRollback)
    assertEquals(2700, mergedRollback.liveClockSeconds)
    assertEquals("45'", mergedRollback.minuteDisplay)
    assertEquals(2000L, mergedRollback.clockFetchedAtMs)

    // 12. Prevent stale score leaking into newer UPCOMING match.
    val staleLiveScore = makeMatch(status = MatchStatus.LIVE, homeScore = 3, awayScore = 1, homeWinner = true, clockSec = 3000, clockFetchedAt = 1000L, fetchedAtMs = 1000L)
    val newerUpcoming = makeMatch(status = MatchStatus.UPCOMING, homeScore = null, awayScore = null, minute = "10:00 مساءً", clockSec = null, clockFetchedAt = 0L, fetchedAtMs = 2000L)
    val mergedNoLeak = repo.mergeMatchItem(existing = staleLiveScore, incoming = newerUpcoming)
    assertEquals(MatchStatus.UPCOMING, mergedNoLeak.status)
    assertEquals(null, mergedNoLeak.homeTeam.score)
    assertEquals(null, mergedNoLeak.awayTeam.score)
    assertFalse(mergedNoLeak.homeTeam.isWinner)

    // 13. Prevent hybrid score from mixing home of primary and away of secondary.
    val baseComplete = makeMatch(status = MatchStatus.LIVE, homeScore = 1, awayScore = 0, homeWinner = true, clockSec = 2400, clockFetchedAt = 1000L, fetchedAtMs = 1000L)
    val partialNewer = makeMatch(status = MatchStatus.LIVE, homeScore = 2, awayScore = null, homeWinner = false, clockSec = 3000, clockFetchedAt = 2000L, fetchedAtMs = 2000L)
    val mergedAtomic = repo.mergeMatchItem(existing = baseComplete, incoming = partialNewer)
    assertEquals(1, mergedAtomic.homeTeam.score)
    assertEquals(0, mergedAtomic.awayTeam.score)
    assertTrue(mergedAtomic.homeTeam.isWinner)

    // 14. Two records with NO timestamps (indeterminate freshness): must NOT pick FINISHED over LIVE or use event count.
    val noTsLive = makeMatch(status = MatchStatus.LIVE, homeScore = 1, awayScore = 0, minute = "70'", clockSec = null, clockFetchedAt = 0L, fetchedAtMs = 0L)
    val noTsFin = makeMatch(
      status = MatchStatus.FINISHED,
      homeScore = 2,
      awayScore = 0,
      minute = "انتهت",
      clockSec = null,
      clockFetchedAt = 0L,
      fetchedAtMs = 0L,
      events = listOf(MatchEvent("ev1", "80'", MatchEventType.GOAL, "Player", null, true)),
    )
    val mergedIndeterminate = repo.mergeMatchItem(existing = noTsLive, incoming = noTsFin)
    assertEquals(MatchStatus.LIVE, mergedIndeterminate.status)
    assertEquals(1, mergedIndeterminate.homeTeam.score)
    assertEquals(0, mergedIndeterminate.awayTeam.score)
  }

  @Test
  fun `resolveMatchStatus separates postponed, canceled, abandoned, suspended, and unknown safely`() {
    val repo = FootballRepository(
      api = object : EspnSoccerApi {
        override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
        override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
        override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
        override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
        override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
      },
      scores365Api = null,
      enableLaunchCacheWarming = false,
    )

    assertEquals(
      MatchStatus.POSTPONED,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "STATUS_POSTPONED", state = "pre")),
    )
    assertEquals(
      MatchStatus.CANCELED,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "STATUS_CANCELED", state = "post")),
    )
    assertEquals(
      MatchStatus.CANCELED,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "STATUS_CANCELLED", state = "pre")),
    )
    assertEquals(
      MatchStatus.ABANDONED,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "STATUS_ABANDONED", state = "post")),
    )
    assertEquals(
      MatchStatus.SUSPENDED,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "STATUS_SUSPENDED", state = "in")),
    )
    assertEquals(
      MatchStatus.SUSPENDED,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "STATUS_INTERRUPTED", state = "pre")),
    )
    assertEquals(
      MatchStatus.LIVE,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "STATUS_FIRST_HALF", state = "in")),
    )
    // state == "in" with conflicting detail text (non-authoritative name) stays LIVE.
    assertEquals(
      MatchStatus.LIVE,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "STATUS_FIRST_HALF", state = "in", detail = "Canceled")),
    )
    assertEquals(
      MatchStatus.FINISHED,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "STATUS_FULL_TIME", state = "post", completed = true)),
    )
    assertEquals(
      MatchStatus.FINISHED,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "STATUS_FINAL", state = "")),
    )
    assertEquals(
      MatchStatus.FINISHED,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "", state = "", shortDetail = "PEN")),
    )
    assertEquals(
      MatchStatus.FINISHED,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "", state = "", shortDetail = "AP")),
    )
    assertEquals(
      MatchStatus.UPCOMING,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "STATUS_SCHEDULED", state = "pre")),
    )
    // SEMI-FINAL with empty state must NOT match FINAL substring.
    assertEquals(
      MatchStatus.UNKNOWN,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "", state = "", detail = "SEMI-FINAL")),
    )
    // Unknown status name with completed/post state resolves to FINISHED.
    assertEquals(
      MatchStatus.FINISHED,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "STATUS_UNKNOWN_CODE", state = "post")),
    )
    // Unknown status name with canceled detail must NOT become UPCOMING.
    assertEquals(
      MatchStatus.CANCELED,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "STATUS_CUSTOM", state = "", detail = "Match Canceled")),
    )
    // Completely unknown status safely maps to UNKNOWN (never UPCOMING).
    assertEquals(
      MatchStatus.UNKNOWN,
      repo.resolveMatchStatus(EspnStatusTypeDto(name = "STATUS_MYSTERY", state = "")),
    )
  }

  @Test
  fun `enrichLineupSourcesWith365Scores requires multi-signal match and blocks ambiguous or unsafe matches`() {
    val repo = FootballRepository(
      api = object : EspnSoccerApi {
        override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
        override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
        override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
        override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
        override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
      },
      scores365Api = null,
      enableLaunchCacheWarming = false,
    )

    // 1. Two players sharing jersey #10: must match by exact full name, never mix them up.
    val dupSources = listOf(
      FootballRepository.EspnLineupSource(
        player = MatchLineupPlayer("أحمد حسن", "10", "MID", true),
        rawName = "Ahmed Hassan",
        athleteId = "e1",
        teamId = "teamA",
      ),
      FootballRepository.EspnLineupSource(
        player = MatchLineupPlayer("كريم علي", "10", "FWD", true),
        rawName = "Karim Ali",
        athleteId = "e2",
        teamId = "teamA",
      ),
    )
    val dupRoot = mapOf(
      1L to Scores365RootMemberDto(id = 1L, name = "كريم علي", nameForURL = "karim-ali", jerseyNumber = 10),
      2L to Scores365RootMemberDto(id = 2L, name = "أحمد حسن", nameForURL = "ahmed-hassan", jerseyNumber = 10),
    )
    val dupComp = Scores365CompetitorDto(
      id = 500L,
      lineups = Scores365LineupsDto(
        members = listOf(
          Scores365LineupMemberDto(id = 1L, status = 1),
          Scores365LineupMemberDto(id = 2L, status = 1),
        ),
      ),
    )
    val dupResult = repo.enrichLineupSourcesWith365Scores(dupSources, dupComp, dupRoot, expectedEspnTeamId = "teamA")
    assertEquals("أحمد حسن", dupResult[0].name)
    assertEquals("كريم علي", dupResult[1].name)

    // 2. Player without jersey number matches confidently via exact Arabic normalized name.
    val noJerseySources = listOf(
      FootballRepository.EspnLineupSource(
        player = MatchLineupPlayer("محمد صلاح", "-", "FWD", true),
        rawName = "Mohamed Salah",
        athleteId = "e3",
        teamId = "teamA",
      ),
    )
    val noJerseyRoot = mapOf(
      3L to Scores365RootMemberDto(id = 3L, name = "مُحَمَّد صَلَاح", nameForURL = "mohammed-sallah", jerseyNumber = 11),
    )
    val noJerseyComp = Scores365CompetitorDto(
      id = 500L,
      lineups = Scores365LineupsDto(members = listOf(Scores365LineupMemberDto(id = 3L, status = 1))),
    )
    val noJerseyResult = repo.enrichLineupSourcesWith365Scores(noJerseySources, noJerseyComp, noJerseyRoot, expectedEspnTeamId = "teamA")
    assertEquals("مُحَمَّد صَلَاح", noJerseyResult[0].name)
    assertEquals("-", noJerseyResult[0].jersey)

    // 3. Player from a DIFFERENT team with the same jersey must NOT be enriched.
    val wrongTeamSources = listOf(
      FootballRepository.EspnLineupSource(
        player = MatchLineupPlayer("John Doe", "9", "FWD", true),
        rawName = "John Doe",
        athleteId = "e4",
        teamId = "teamB",
      ),
    )
    val wrongTeamRoot = mapOf(
      4L to Scores365RootMemberDto(id = 4L, name = "جون دو", nameForURL = "john-doe", jerseyNumber = 9),
    )
    val wrongTeamComp = Scores365CompetitorDto(
      id = 500L,
      lineups = Scores365LineupsDto(members = listOf(Scores365LineupMemberDto(id = 4L, status = 1))),
    )
    val wrongTeamResult = repo.enrichLineupSourcesWith365Scores(wrongTeamSources, wrongTeamComp, wrongTeamRoot, expectedEspnTeamId = "teamA")
    assertEquals("John Doe", wrongTeamResult[0].name)

    // 4. Missing src.teamId must NOT silently bypass team verification.
    val missingTeamSources = listOf(
      FootballRepository.EspnLineupSource(
        player = MatchLineupPlayer("John Doe", "9", "FWD", true),
        rawName = "John Doe",
        athleteId = "e4_missing",
        teamId = null,
      ),
    )
    val missingTeamResult = repo.enrichLineupSourcesWith365Scores(missingTeamSources, wrongTeamComp, wrongTeamRoot, expectedEspnTeamId = "teamA")
    assertEquals("John Doe", missingTeamResult[0].name)

    // 5. Same jersey number with different name must NOT match.
    val unconfirmedSources = listOf(
      FootballRepository.EspnLineupSource(
        player = MatchLineupPlayer("Bruno Fernandes", "8", "MID", true),
        rawName = "Bruno Fernandes",
        athleteId = "e5",
        teamId = "teamA",
      ),
    )
    val unconfirmedRoot = mapOf(
      5L to Scores365RootMemberDto(id = 5L, name = "أندريس إنييستا", nameForURL = "andres-iniesta", jerseyNumber = 8),
    )
    val unconfirmedComp = Scores365CompetitorDto(
      id = 500L,
      lineups = Scores365LineupsDto(members = listOf(Scores365LineupMemberDto(id = 5L, status = 1))),
    )
    val unconfirmedResult = repo.enrichLineupSourcesWith365Scores(unconfirmedSources, unconfirmedComp, unconfirmedRoot, expectedEspnTeamId = "teamA")
    assertEquals("Bruno Fernandes", unconfirmedResult[0].name)

    // 6. Exact same name with conflicting jersey number MUST be rejected without reliable ID.
    val jerseyConflictSources = listOf(
      FootballRepository.EspnLineupSource(
        player = MatchLineupPlayer("Bruno Fernandes", "8", "MID", true),
        rawName = "Bruno Fernandes",
        athleteId = "e6",
        teamId = "teamA",
      ),
    )
    val jerseyConflictRoot = mapOf(
      6L to Scores365RootMemberDto(id = 6L, name = "برونو فيرنانديز", nameForURL = "bruno-fernandes", jerseyNumber = 18),
    )
    val jerseyConflictComp = Scores365CompetitorDto(
      id = 500L,
      lineups = Scores365LineupsDto(members = listOf(Scores365LineupMemberDto(id = 6L, status = 1))),
    )
    val jerseyConflictResult = repo.enrichLineupSourcesWith365Scores(jerseyConflictSources, jerseyConflictComp, jerseyConflictRoot, expectedEspnTeamId = "teamA")
    assertEquals("Bruno Fernandes", jerseyConflictResult[0].name)

    // 7. Surname-only match (even with matching unique jersey) MUST be rejected.
    val surnameOnlySources = listOf(
      FootballRepository.EspnLineupSource(
        player = MatchLineupPlayer("Bruno Fernandes", "8", "MID", true),
        rawName = "Bruno Fernandes",
        athleteId = "e7",
        teamId = "teamA",
      ),
    )
    val surnameOnlyRoot = mapOf(
      7L to Scores365RootMemberDto(id = 7L, name = "ماتيوس فيرنانديز", nameForURL = "matheus-fernandes", jerseyNumber = 8),
    )
    val surnameOnlyComp = Scores365CompetitorDto(
      id = 500L,
      lineups = Scores365LineupsDto(members = listOf(Scores365LineupMemberDto(id = 7L, status = 1))),
    )
    val surnameOnlyResult = repo.enrichLineupSourcesWith365Scores(surnameOnlySources, surnameOnlyComp, surnameOnlyRoot, expectedEspnTeamId = "teamA")
    assertEquals("Bruno Fernandes", surnameOnlyResult[0].name)

    // 8. Two ESPN players competing equally for ONE 365Scores player: reverse ambiguity MUST reject both!
    val twoEspnSources = listOf(
      FootballRepository.EspnLineupSource(
        player = MatchLineupPlayer("Alex Silva", "5", "DEF", true),
        rawName = "Alex Silva",
        athleteId = "e8a",
        teamId = "teamA",
      ),
      FootballRepository.EspnLineupSource(
        player = MatchLineupPlayer("Alex Silva", "5", "MID", true),
        rawName = "Alex Silva",
        athleteId = "e8b",
        teamId = "teamA",
      ),
    )
    val singleS365Root = mapOf(
      8L to Scores365RootMemberDto(id = 8L, name = "أليكس سيلفا", nameForURL = "alex-silva", jerseyNumber = 5),
    )
    val singleS365Comp = Scores365CompetitorDto(
      id = 500L,
      lineups = Scores365LineupsDto(members = listOf(Scores365LineupMemberDto(id = 8L, status = 1))),
    )
    val reverseAmbigResult = repo.enrichLineupSourcesWith365Scores(twoEspnSources, singleS365Comp, singleS365Root, expectedEspnTeamId = "teamA")
    assertEquals("Alex Silva", reverseAmbigResult[0].name)
    assertEquals("Alex Silva", reverseAmbigResult[1].name)

    // 9. One ESPN player competing equally against TWO 365Scores players: forward ambiguity MUST reject!
    val oneEspnSources = listOf(
      FootballRepository.EspnLineupSource(
        player = MatchLineupPlayer("Alex Silva", "5", "DEF", true),
        rawName = "Alex Silva",
        athleteId = "e9",
        teamId = "teamA",
      ),
    )
    val twoS365Root = mapOf(
      9L to Scores365RootMemberDto(id = 9L, name = "أليكس سيلفا 1", nameForURL = "alex-silva", jerseyNumber = 5),
      10L to Scores365RootMemberDto(id = 10L, name = "أليكس سيلفا 2", nameForURL = "alex-silva", jerseyNumber = 5),
    )
    val twoS365Comp = Scores365CompetitorDto(
      id = 500L,
      lineups = Scores365LineupsDto(
        members = listOf(
          Scores365LineupMemberDto(id = 9L, status = 1),
          Scores365LineupMemberDto(id = 10L, status = 1),
        ),
      ),
    )
    val forwardAmbigResult = repo.enrichLineupSourcesWith365Scores(oneEspnSources, twoS365Comp, twoS365Root, expectedEspnTeamId = "teamA")
    assertEquals("Alex Silva", forwardAmbigResult[0].name)

    // 10. Reliable player ID mapping resolves jersey/name differences safely.
    val idMappedResult = repo.enrichLineupSourcesWith365Scores(
      espnSources = jerseyConflictSources,
      s365Comp = jerseyConflictComp,
      s365RootById = jerseyConflictRoot,
      expectedEspnTeamId = "teamA",
      reliablePlayerIdMap = mapOf("e6" to 6L),
    )
    assertEquals("برونو فيرنانديز", idMappedResult[0].name)
  }

  @Test
  fun `getMatchDetail returns failure instead of empty success when summary fails without cached detail`() = runTest {
    var shouldFailSummary = false
    val espnApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        return EspnScoreboardResponse(
          events = listOf(
            EspnEventDto(
              id = "ev_detail_test",
              date = "2026-12-21T17:00Z",
              competitions = listOf(
                EspnCompetitionDto(
                  id = "ev_detail_test",
                  date = "2026-12-21T17:00Z",
                  status = EspnStatusDto(type = EspnStatusTypeDto(state = "in", name = "STATUS_FIRST_HALF")),
                  competitors = listOf(
                    EspnCompetitorDto(homeAway = "home", score = "1", team = EspnTeamDto(id = "10", displayName = "Team A")),
                    EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "20", displayName = "Team B")),
                  ),
                ),
              ),
            ),
          ),
        )
      }

      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()

      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        if (shouldFailSummary) throw java.io.IOException("Summary unreachable")
        return EspnMatchSummaryResponse(
          header = EspnSummaryHeaderDto(
            id = eventId,
            league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
            competitions = listOf(
              EspnCompetitionDto(
                id = eventId,
                date = "2026-12-21T17:00Z",
                status = EspnStatusDto(type = EspnStatusTypeDto(state = "in", name = "STATUS_FIRST_HALF")),
                competitors = listOf(
                  EspnCompetitorDto(homeAway = "home", score = "1", team = EspnTeamDto(id = "10", displayName = "Team A")),
                  EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "20", displayName = "Team B")),
                ),
              ),
            ),
          ),
          gameInfo = EspnGameInfoDto(attendance = 52000),
        )
      }

      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
    }

    val repo = FootballRepository(api = espnApi, scores365Api = null, enableLaunchCacheWarming = false)

    // Populate ONLY basic match cache via scoreboard (no detail cached yet).
    val dayRes = repo.getMatchesForDate(MatchDay(2026, 12, 21), forceRefresh = true)
    assertTrue(dayRes.isSuccess)
    org.junit.Assert.assertNotNull(repo.getCachedMatch("ev_detail_test"))

    // 1. Fail summary with NO cached detail (even though basic match exists): MUST return failure.
    shouldFailSummary = true
    val failNoCache = repo.getMatchDetail("eng.1", "ev_detail_test", forceRefresh = false)
    assertTrue(failNoCache.isFailure)
    // Basic match cache must still remain intact for header preview.
    org.junit.Assert.assertNotNull(repo.getCachedMatch("ev_detail_test"))

    // 2. Succeed summary: returns real detail and caches it.
    shouldFailSummary = false
    val ok = repo.getMatchDetail("eng.1", "ev_detail_test", forceRefresh = true)
    assertTrue(ok.isSuccess)
    assertEquals("52,000", ok.getOrThrow().attendance)

    // 3. Fail summary WITH cached detail (non-forced): returns cached detail.
    shouldFailSummary = true
    val failWithCache = repo.getMatchDetail("eng.1", "ev_detail_test", forceRefresh = false)
    assertTrue(failWithCache.isSuccess)
    assertEquals("52,000", failWithCache.getOrThrow().attendance)
  }

  private fun buildScoreboardEvent(
    eventId: String = "ev_ts_1",
    homeScore: String = "1",
    awayScore: String = "0",
    state: String = "in",
    statusName: String = "STATUS_FIRST_HALF",
    displayClock: String = "40'",
    clock: Double = 2400.0,
    leagueSlug: String? = null,
    leagueName: String? = null,
    leagueId: String? = null,
  ): EspnScoreboardResponse {
    val leagueDto = if (leagueSlug != null || leagueName != null || leagueId != null) {
      EspnLeagueDto(id = leagueId, name = leagueName, slug = leagueSlug)
    } else {
      null
    }
    return EspnScoreboardResponse(
      leagues = listOfNotNull(leagueDto),
      events = listOf(
        EspnEventDto(
          id = eventId,
          date = "2026-12-21T17:00Z",
          competitions = listOf(
            EspnCompetitionDto(
              id = eventId,
              date = "2026-12-21T17:00Z",
              status = EspnStatusDto(
                clock = clock,
                displayClock = displayClock,
                type = EspnStatusTypeDto(state = state, name = statusName),
              ),
              competitors = listOf(
                EspnCompetitorDto(homeAway = "home", score = homeScore, team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                EspnCompetitorDto(homeAway = "away", score = awayScore, team = EspnTeamDto(id = "20", displayName = "Chelsea")),
              ),
              league = leagueDto,
            ),
          ),
        ),
      ),
    )
  }

  private fun <T> retrofitRawResponse(
    body: T,
    url: String = "https://site.api.espn.com/apis/site/v2/sports/soccer/all/scoreboard?dates=20261221",
    networkCode: Int? = 200,
    networkTs: Long? = null,
    cacheTs: Long? = null,
    cacheDateHeader: String? = null,
  ): retrofit2.Response<T> {
    val req = okhttp3.Request.Builder().url(url).build()
    val builder = okhttp3.Response.Builder()
      .request(req)
      .protocol(okhttp3.Protocol.HTTP_1_1)
      .code(200)
      .message("OK")
      .body("{}".toResponseBody(null))
    if (networkCode != null && networkTs != null) {
      builder.networkResponse(
        okhttp3.Response.Builder()
          .request(req)
          .protocol(okhttp3.Protocol.HTTP_1_1)
          .code(networkCode)
          .message(if (networkCode == 304) "Not Modified" else "OK")
          .receivedResponseAtMillis(networkTs)
          .build(),
      )
      if (networkCode != 304) {
        builder.receivedResponseAtMillis(networkTs)
      }
    }
    if (cacheTs != null || cacheDateHeader != null) {
      val cb = okhttp3.Response.Builder()
        .request(req)
        .protocol(okhttp3.Protocol.HTTP_1_1)
        .code(200)
        .message("OK")
      if (cacheTs != null) cb.receivedResponseAtMillis(cacheTs)
      if (cacheDateHeader != null) cb.header("Date", cacheDateHeader)
      builder.cacheResponse(cb.build())
    }
    return retrofit2.Response.success(body, builder.build())
  }

  private fun buildRealRetrofitRawApi(client: okhttp3.OkHttpClient): com.example.data.remote.EspnSoccerRawApi =
    retrofit2.Retrofit.Builder()
      .baseUrl("https://site.api.espn.com/")
      .client(client)
      .addConverterFactory(retrofit2.converter.moshi.MoshiConverterFactory.create(NetworkModule.espnMoshi))
      .build()
      .create(com.example.data.remote.EspnSoccerRawApi::class.java)

  private fun scoreboardJson(
    eventId: String = "ev_ts_1",
    homeScore: String,
    awayScore: String,
    state: String = "in",
    statusName: String = "STATUS_FIRST_HALF",
    displayClock: String = "40'",
    clock: Double = 2400.0,
    leagueSlug: String = "eng.1",
    leagueName: String = "Premier League",
    leagueId: String = "23",
  ): String = """
    {
      "leagues": [{"id":"$leagueId","name":"$leagueName","slug":"$leagueSlug"}],
      "events": [{
        "id":"$eventId",
        "date":"2026-12-21T17:00Z",
        "competitions":[{
          "id":"$eventId",
          "date":"2026-12-21T17:00Z",
          "status":{"clock":$clock,"displayClock":"$displayClock","type":{"state":"$state","name":"$statusName"}},
          "competitors":[
            {"homeAway":"home","score":"$homeScore","team":{"id":"10","displayName":"Arsenal"}},
            {"homeAway":"away","score":"$awayScore","team":{"id":"20","displayName":"Chelsea"}}
          ],
          "league":{"id":"$leagueId","name":"$leagueName","slug":"$leagueSlug"}
        }]
      }]
    }
  """.trimIndent()

  @Test
  fun `concurrent same-URL requests via real OkHttp and Retrofit never swap metadata in either completion order`() = runTest {
    val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun runInterleaved(staleFinishesFirst: Boolean) {
      val reqCounter = java.util.concurrent.atomic.AtomicInteger(0)
      val bothEntered = java.util.concurrent.CountDownLatch(2)
      val firstFinished = java.util.concurrent.CountDownLatch(1)

      val client = okhttp3.OkHttpClient.Builder()
        .addInterceptor { chain ->
          val idx = reqCounter.incrementAndGet()
          bothEntered.countDown()
          assertTrue(bothEntered.await(5, java.util.concurrent.TimeUnit.SECONDS))

          val isStale = (idx == 1)
          if (staleFinishesFirst && !isStale) {
            assertTrue(firstFinished.await(5, java.util.concurrent.TimeUnit.SECONDS))
          } else if (!staleFinishesFirst && isStale) {
            assertTrue(firstFinished.await(5, java.util.concurrent.TimeUnit.SECONDS))
          }

          val req = chain.request()
          val resp = if (isStale) {
            okhttp3.Response.Builder()
              .request(req)
              .protocol(okhttp3.Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .body(scoreboardJson(homeScore = "1", awayScore = "0").toResponseBody(jsonMediaType))
              .cacheResponse(
                okhttp3.Response.Builder()
                  .request(req)
                  .protocol(okhttp3.Protocol.HTTP_1_1)
                  .code(200)
                  .message("OK")
                  .receivedResponseAtMillis(10_000L)
                  .build(),
              )
              .build()
          } else {
            okhttp3.Response.Builder()
              .request(req)
              .protocol(okhttp3.Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .body(scoreboardJson(homeScore = "2", awayScore = "0").toResponseBody(jsonMediaType))
              .receivedResponseAtMillis(20_000L)
              .networkResponse(
                okhttp3.Response.Builder()
                  .request(req)
                  .protocol(okhttp3.Protocol.HTTP_1_1)
                  .code(200)
                  .message("OK")
                  .receivedResponseAtMillis(20_000L)
                  .build(),
              )
              .build()
          }

          if ((staleFinishesFirst && isStale) || (!staleFinishesFirst && !isStale)) {
            firstFinished.countDown()
          }
          resp
        }
        .build()

      val rawApi = buildRealRetrofitRawApi(client)
      val (resA, resB) = kotlinx.coroutines.coroutineScope {
        val a = async(kotlinx.coroutines.Dispatchers.IO) {
          rawApi.getScoreboard("all", "20261221")
        }
        val b = async(kotlinx.coroutines.Dispatchers.IO) {
          rawApi.getScoreboard("all", "20261221")
        }
        a.await() to b.await()
      }

      val results = listOf(resA, resB).associateBy {
        it.body()!!.events!!.first().competitions!!.first().competitors!!.first { c -> c.homeAway == "home" }.score
      }
      val staleMeta = NetworkModule.extractResponseMeta(results.getValue("1").raw())
      val freshMeta = NetworkModule.extractResponseMeta(results.getValue("2").raw())

      assertEquals(FetchSource.HTTP_CACHE, staleMeta.source)
      assertEquals(10_000L, staleMeta.fetchedAtMs)
      assertEquals(FetchSource.NETWORK, freshMeta.source)
      assertEquals(20_000L, freshMeta.fetchedAtMs)
    }

    // 1. Stale HTTP_CACHE completes before fresh NETWORK.
    runInterleaved(staleFinishesFirst = true)
    // 2. Reverse order: fresh NETWORK completes before stale HTTP_CACHE.
    runInterleaved(staleFinishesFirst = false)
  }

  @Test
  fun `HTTP 304 revalidation with real OkHttp disk cache does not grant fake freshness`() = runTest {
    val cacheDir = java.nio.file.Files.createTempDirectory("malaeb_304_test").toFile()
    val networkHits = java.util.concurrent.atomic.AtomicInteger(0)
    val observedIfNoneMatch = java.util.concurrent.atomic.AtomicReference<String?>(null)
    val bodyBytes = scoreboardJson(homeScore = "1", awayScore = "0").toByteArray(Charsets.UTF_8)
    val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/") { exchange ->
      val hit = networkHits.incrementAndGet()
      if (hit == 1) {
        exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
        exchange.responseHeaders.add("ETag", "\"v1\"")
        exchange.responseHeaders.add("Cache-Control", "max-age=0")
        exchange.sendResponseHeaders(200, bodyBytes.size.toLong())
        exchange.responseBody.use { it.write(bodyBytes) }
      } else {
        observedIfNoneMatch.set(exchange.requestHeaders.getFirst("If-None-Match"))
        exchange.responseHeaders.add("ETag", "\"v1\"")
        exchange.responseHeaders.add("Date", "Wed, 21 Dec 2033 23:00:00 GMT")
        exchange.sendResponseHeaders(304, -1)
        exchange.close()
      }
    }
    server.start()
    try {
      val baseUrl = "http://127.0.0.1:${server.address.port}/"
      val client = okhttp3.OkHttpClient.Builder()
        .cache(okhttp3.Cache(cacheDir, 2L * 1024L * 1024L))
        .build()

      val rawApi = retrofit2.Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(retrofit2.converter.moshi.MoshiConverterFactory.create(NetworkModule.espnMoshi))
        .build()
        .create(com.example.data.remote.EspnSoccerRawApi::class.java)

      val firstResp = rawApi.getScoreboard("all", "20261221")
      val firstMeta = NetworkModule.extractResponseMeta(firstResp.raw())
      assertEquals(FetchSource.NETWORK, firstMeta.source)
      assertTrue(firstMeta.fetchedAtMs > 0L)

      Thread.sleep(25L)
      val secondResp = rawApi.getScoreboard("all", "20261221")
      val secondMeta = NetworkModule.extractResponseMeta(secondResp.raw())
      assertEquals(2, networkHits.get())
      assertEquals("\"v1\"", observedIfNoneMatch.get())
      assertEquals(FetchSource.HTTP_CACHE, secondMeta.source)
      assertTrue(secondMeta.isRevalidated304)
      // Must preserve the original cached body's received timestamp (never jump to 2033 Date header or new network time).
      assertEquals(firstMeta.fetchedAtMs, secondMeta.fetchedAtMs)

      // Pure 304 without cacheResponse.receivedResponseAtMillis + future Date header must return 0L.
      val noCacheTs304 = retrofitRawResponse(
        body = EspnScoreboardResponse(),
        networkCode = 304,
        networkTs = 999_999L,
        cacheTs = null,
        cacheDateHeader = "Wed, 21 Dec 2033 23:00:00 GMT",
      )
      val noCacheTsMeta = NetworkModule.extractResponseMeta(noCacheTs304.raw())
      assertEquals(0L, noCacheTsMeta.fetchedAtMs)
      assertTrue(noCacheTsMeta.isRevalidated304)
    } finally {
      server.stop(0)
      cacheDir.deleteRecursively()
    }
  }

  @Test
  fun `rawScoreboardCache never regresses when late stale response arrives and rejects negative clock age`() = runTest {
    val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    val todayHits = java.util.concurrent.atomic.AtomicInteger(0)
    val staleEntered = java.util.concurrent.CountDownLatch(1)
    val freshStored = java.util.concurrent.CountDownLatch(1)
    var fakeNow = 25_000L

    val client = okhttp3.OkHttpClient.Builder()
      .addInterceptor { chain ->
        val req = chain.request()
        if (req.url.queryParameter("dates") != "20261221") {
          return@addInterceptor okhttp3.Response.Builder()
            .request(req)
            .protocol(okhttp3.Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body("""{"leagues":[],"events":[]}""".toResponseBody(jsonMediaType))
            .receivedResponseAtMillis(20_000L)
            .networkResponse(
              okhttp3.Response.Builder()
                .request(req)
                .protocol(okhttp3.Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .receivedResponseAtMillis(20_000L)
                .build(),
            )
            .build()
        }
        val idx = todayHits.incrementAndGet()
        when (idx) {
          1 -> {
            // Stale HTTP_CACHE (1-0 @ 10_000L) enters first, then waits until fresh (2-0 @ 20_000L) has written cache.
            staleEntered.countDown()
            assertTrue(freshStored.await(5, java.util.concurrent.TimeUnit.SECONDS))
            okhttp3.Response.Builder()
              .request(req)
              .protocol(okhttp3.Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .body(scoreboardJson(homeScore = "1", awayScore = "0").toResponseBody(jsonMediaType))
              .cacheResponse(
                okhttp3.Response.Builder()
                  .request(req)
                  .protocol(okhttp3.Protocol.HTTP_1_1)
                  .code(200)
                  .message("OK")
                  .receivedResponseAtMillis(10_000L)
                  .build(),
              )
              .build()
          }
          2 -> {
            okhttp3.Response.Builder()
              .request(req)
              .protocol(okhttp3.Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .body(scoreboardJson(homeScore = "2", awayScore = "0").toResponseBody(jsonMediaType))
              .receivedResponseAtMillis(20_000L)
              .networkResponse(
                okhttp3.Response.Builder()
                  .request(req)
                  .protocol(okhttp3.Protocol.HTTP_1_1)
                  .code(200)
                  .message("OK")
                  .receivedResponseAtMillis(20_000L)
                  .build(),
              )
              .build()
          }
          else -> {
            // Post-rollback refetch: proves fetchScoreboardCoalesced rejected negative clock age and refetched.
            okhttp3.Response.Builder()
              .request(req)
              .protocol(okhttp3.Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .body(scoreboardJson(homeScore = "3", awayScore = "0").toResponseBody(jsonMediaType))
              .receivedResponseAtMillis(30_000L)
              .networkResponse(
                okhttp3.Response.Builder()
                  .request(req)
                  .protocol(okhttp3.Protocol.HTTP_1_1)
                  .code(200)
                  .message("OK")
                  .receivedResponseAtMillis(30_000L)
                  .build(),
              )
              .build()
          }
        }
      }
      .build()

    val repo = FootballRepository(
      api = FakeEspnSoccerApi(),
      scores365Api = null,
      rawApi = buildRealRetrofitRawApi(client),
      clock = { fakeNow },
    )
    val day = MatchDay(2026, 12, 21)

    // Launch staleJob first, wait until it enters the interceptor, then launch uncoalesced freshJob.
    kotlinx.coroutines.coroutineScope {
      val staleJob = async(kotlinx.coroutines.Dispatchers.IO) {
        repo.getMatchesForDate(day, forceRefresh = true)
      }
      assertTrue(staleEntered.await(5, java.util.concurrent.TimeUnit.SECONDS))
      val freshJob = async(kotlinx.coroutines.Dispatchers.IO) {
        val res = repo.getMatchesForDate(day, forceRefresh = true)
        freshStored.countDown()
        res
      }
      val freshRes = freshJob.await().getOrThrow().single()
      val staleRes = staleJob.await().getOrThrow().single()
      assertEquals(2, freshRes.homeTeam.score)
      assertEquals(20_000L, freshRes.fetchedAtMs)
      // getMatchesForDate now returns the final merged cached list so callers never receive rejected stale data.
      assertEquals(2, staleRes.homeTeam.score)
      assertEquals(20_000L, staleRes.fetchedAtMs)
    }

    // Subsequent read from rawScoreboardCache via getLiveMatches(forceRefresh = false) MUST hit cache for today (no refetch) and still see 2-0 @ 20_000L.
    val hitsBeforeCachedRead = todayHits.get()
    assertEquals(2, hitsBeforeCachedRead)
    val cachedLive = repo.getLiveMatches(forceRefresh = false, referenceToday = day).getOrThrow().single()
    assertEquals(hitsBeforeCachedRead, todayHits.get())
    assertEquals(2, cachedLive.homeTeam.score)
    assertEquals(20_000L, cachedLive.fetchedAtMs)

    // Clock rollback: fakeNow < cachedAtMs MUST invalidate TTL in both isDateCacheFresh and fetchScoreboardCoalesced.
    fakeNow = 5_000L
    assertFalse(repo.isDateCacheFresh(day))
    val refetchedAfterRollback = repo.getMatchesForDate(day, forceRefresh = false).getOrThrow().single()
    assertEquals(hitsBeforeCachedRead + 1, todayHits.get())
    assertEquals(3, refetchedAfterRollback.homeTeam.score)
    assertEquals(30_000L, refetchedAfterRollback.fetchedAtMs)
  }

  @Test
  fun `re-reading rawScoreboardCache does not advance fetchedAtMs`() = runTest {
    val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    var hits = 0
    var fakeNow = 10_000L
    val client = okhttp3.OkHttpClient.Builder()
      .addInterceptor { chain ->
        hits++
        okhttp3.Response.Builder()
          .request(chain.request())
          .protocol(okhttp3.Protocol.HTTP_1_1)
          .code(200)
          .message("OK")
          .body(scoreboardJson(homeScore = "1", awayScore = "0").toResponseBody(jsonMediaType))
          .receivedResponseAtMillis(10_000L)
          .networkResponse(
            okhttp3.Response.Builder()
              .request(chain.request())
              .protocol(okhttp3.Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .receivedResponseAtMillis(10_000L)
              .build(),
          )
          .build()
      }
      .build()

    val repo = FootballRepository(
      api = FakeEspnSoccerApi(),
      scores365Api = null,
      rawApi = buildRealRetrofitRawApi(client),
      clock = { fakeNow },
    )
    val day = MatchDay(2026, 12, 21)
    val first = repo.getLiveMatches(forceRefresh = true, referenceToday = day).getOrThrow().single()
    assertEquals(10_000L, first.fetchedAtMs)
    val hitsAfterFirst = hits

    // Advance clock by 8s (< 15s rawScoreboardCache TTL): getMatchesForDate re-parses the exact cached response.
    fakeNow = 18_000L
    val second = repo.getMatchesForDate(day, forceRefresh = false).getOrThrow().single()
    assertEquals(hitsAfterFirst, hits)
    assertEquals(10_000L, second.fetchedAtMs)
  }

  @Test
  fun `missing metadata and Date-only cache header never invent freshness`() = runTest {
    val dateOnlyCacheResp = retrofitRawResponse(
      body = buildScoreboardEvent(homeScore = "1", awayScore = "0", leagueSlug = "eng.1", leagueName = "Premier League", leagueId = "23"),
      networkCode = null,
      networkTs = null,
      cacheTs = null,
      cacheDateHeader = "Wed, 21 Dec 2033 23:00:00 GMT",
    )
    val dateOnlyMeta = NetworkModule.extractResponseMeta(dateOnlyCacheResp.raw())
    assertEquals(FetchSource.HTTP_CACHE, dateOnlyMeta.source)
    assertEquals(0L, dateOnlyMeta.fetchedAtMs)

    val bareRepo = FootballRepository(
      api = object : EspnSoccerApi {
        override suspend fun getScoreboard(league: String, dates: String) =
          buildScoreboardEvent(homeScore = "1", awayScore = "0", leagueSlug = "eng.1", leagueName = "Premier League", leagueId = "23")
        override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
        override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
        override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
        override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
      },
      scores365Api = null,
      clock = { 60_000L },
    )
    val bareMatch = bareRepo.getMatchesForDate(MatchDay(2026, 12, 21), forceRefresh = true).getOrThrow().single()
    assertEquals(0L, bareMatch.fetchedAtMs)
    assertEquals(0L, bareMatch.clockFetchedAtMs)
  }

  @Test
  fun `getMatchDetail does not leak cached clockFetchedAtMs when summary has unknown fetchedAtMs`() = runTest {
    val summaryBody = EspnMatchSummaryResponse(
      header = EspnSummaryHeaderDto(
        id = "ev_ts_1",
        league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
        competitions = listOf(
          EspnCompetitionDto(
            id = "ev_ts_1",
            date = "2026-12-21T17:00Z",
            status = EspnStatusDto(
              clock = 2400.0,
              displayClock = "40'",
              type = EspnStatusTypeDto(state = "in", name = "STATUS_FIRST_HALF"),
            ),
            competitors = listOf(
              EspnCompetitorDto(homeAway = "home", score = "1", team = EspnTeamDto(id = "10", displayName = "Arsenal")),
              EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "20", displayName = "Chelsea")),
            ),
          ),
        ),
      ),
    )
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String) =
        retrofitRawResponse(
          body = buildScoreboardEvent(
            homeScore = "1",
            awayScore = "0",
            displayClock = "40'",
            clock = 2400.0,
            leagueSlug = "eng.1",
            leagueName = "Premier League",
            leagueId = "23",
          ),
          networkCode = 200,
          networkTs = 10_000L,
        )
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) =
        retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getMatchSummary(league: String, eventId: String) =
        retrofitRawResponse(
          body = summaryBody,
          url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/summary?event=$eventId",
          networkCode = null,
          networkTs = null,
          cacheTs = null,
          cacheDateHeader = "Wed, 21 Dec 2033 23:00:00 GMT",
        )
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) =
        retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) =
        retrofit2.Response.success(EspnStandingsResponse())
    }
    val repo = FootballRepository(
      api = FakeEspnSoccerApi(),
      scores365Api = null,
      rawApi = rawApi,
      clock = { 50_000L },
    )

    val dayMatch = repo.getMatchesForDate(MatchDay(2026, 12, 21), forceRefresh = true).getOrThrow().single()
    assertEquals(10_000L, dayMatch.fetchedAtMs)
    assertEquals(10_000L, dayMatch.clockFetchedAtMs)

    val detail = repo.getMatchDetail("eng.1", "ev_ts_1", forceRefresh = true).getOrThrow()
    assertEquals(0L, detail.match.fetchedAtMs)
    assertEquals(0L, detail.match.clockFetchedAtMs)
  }

  @Test
  fun `fresh network response preserves league metadata and ticking LIVE clock with real Response raw`() = runTest {
    var step = 0
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String) =
        if (step == 0) {
          retrofitRawResponse(
            body = buildScoreboardEvent(
              homeScore = "1",
              awayScore = "0",
              displayClock = "40'",
              clock = 2400.0,
              leagueSlug = "eng.1",
              leagueName = "Premier League",
              leagueId = "23",
            ),
            networkCode = 200,
            networkTs = 10_000L,
          )
        } else {
          retrofitRawResponse(
            body = buildScoreboardEvent(
              homeScore = "2",
              awayScore = "1",
              displayClock = "45'",
              clock = 2700.0,
            ),
            networkCode = 200,
            networkTs = 50_000L,
          )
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
    val repo = FootballRepository(
      api = FakeEspnSoccerApi(),
      scores365Api = null,
      rawApi = rawApi,
      clock = { if (step == 0) 10_000L else 50_000L },
    )

    val day = MatchDay(2026, 12, 21)
    val first = repo.getMatchesForDate(day, forceRefresh = true).getOrThrow().single()
    assertEquals("40:30", formatLiveClockWithSeconds(first, nowMs = 40_000L))

    step = 1
    val updated = repo.refreshLiveMatches(day).getOrThrow().single()
    assertEquals(2, updated.homeTeam.score)
    assertEquals(1, updated.awayTeam.score)
    assertEquals(50_000L, updated.fetchedAtMs)
    assertEquals(50_000L, updated.clockFetchedAtMs)
    assertEquals("eng.1", updated.leagueSlug)
    assertEquals("45:15", formatLiveClockWithSeconds(updated, nowMs = 65_000L))
  }

  @Test
  fun `concurrent non-forced calls coalesce detail, standings, league season, team season, and month scoreboard`() = runTest {
    val summaryCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val standingsCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val leagueSeasonCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val teamScheduleCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val monthBoardCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val summaryEntered = kotlinx.coroutines.CompletableDeferred<Unit>()
    val standingsEntered = kotlinx.coroutines.CompletableDeferred<Unit>()
    val leagueSeasonEntered = kotlinx.coroutines.CompletableDeferred<Unit>()
    val teamScheduleEntered = kotlinx.coroutines.CompletableDeferred<Unit>()
    val monthBoardEntered = kotlinx.coroutines.CompletableDeferred<Unit>()
    val clockCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val trackWave2Clock = java.util.concurrent.atomic.AtomicBoolean(false)
    val wave2ClockRemaining = java.util.concurrent.atomic.AtomicInteger(5)
    val wave2ClockBarrier = kotlinx.coroutines.CompletableDeferred<Unit>()
    val gate = kotlinx.coroutines.CompletableDeferred<Unit>()

    val summaryResponse = EspnMatchSummaryResponse(
      header = EspnSummaryHeaderDto(
        id = "ev_coal_1",
        league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
        competitions = listOf(
          EspnCompetitionDto(
            id = "ev_coal_1",
            date = "2026-12-21T17:00Z",
            status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", name = "STATUS_SCHEDULED")),
            competitors = listOf(
              EspnCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "359", displayName = "Arsenal")),
              EspnCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "363", displayName = "Chelsea")),
            ),
          ),
        ),
      ),
    )
    val standingsResponse = EspnStandingsResponse(
      children = listOf(
        EspnStandingsChildDto(
          name = "Premier League",
          standings = EspnStandingsTableDto(
            entries = listOf(
              EspnStandingsEntryDto(
                team = EspnTeamDto(id = "359", displayName = "Arsenal"),
                stats = listOf(EspnStandingsStatDto(name = "rank", value = 1.0)),
              ),
            ),
          ),
        ),
      ),
    )
    val teamScheduleResponse = EspnTeamScheduleResponse(
      events = listOf(
        EspnTeamScheduleEventDto(
          id = "ev_team_1",
          date = "2026-12-21T17:00Z",
          competitions = listOf(
            EspnTeamScheduleCompetitionDto(
              id = "ev_team_1",
              status = EspnStatusDto(type = EspnStatusTypeDto(state = "pre", name = "STATUS_SCHEDULED")),
              competitors = listOf(
                EspnTeamScheduleCompetitorDto(homeAway = "home", team = EspnTeamDto(id = "359", displayName = "Arsenal")),
                EspnTeamScheduleCompetitorDto(homeAway = "away", team = EspnTeamDto(id = "363", displayName = "Chelsea")),
              ),
            ),
          ),
        ),
      ),
    )
    val boardResponse = buildScoreboardEvent(
      eventId = "ev_month_1",
      homeScore = "0",
      awayScore = "0",
      state = "pre",
      statusName = "STATUS_SCHEDULED",
      displayClock = "",
      clock = 0.0,
      leagueSlug = "eng.1",
      leagueName = "Premier League",
      leagueId = "23",
    )

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String): EspnScoreboardResponse {
        monthBoardCalls.incrementAndGet()
        monthBoardEntered.complete(Unit)
        gate.await()
        return boardResponse
      }

      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?): EspnScoreboardResponse {
        leagueSeasonCalls.incrementAndGet()
        leagueSeasonEntered.complete(Unit)
        gate.await()
        return boardResponse
      }

      override suspend fun getMatchSummary(league: String, eventId: String): EspnMatchSummaryResponse {
        summaryCalls.incrementAndGet()
        summaryEntered.complete(Unit)
        gate.await()
        return summaryResponse
      }

      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?): EspnTeamScheduleResponse {
        teamScheduleCalls.incrementAndGet()
        teamScheduleEntered.complete(Unit)
        gate.await()
        return teamScheduleResponse
      }

      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse {
        standingsCalls.incrementAndGet()
        standingsEntered.complete(Unit)
        gate.await()
        return standingsResponse
      }
    }

    val repo = FootballRepository(
      api = api,
      scores365Api = null,
      clock = {
        clockCalls.incrementAndGet()
        if (trackWave2Clock.get() && wave2ClockRemaining.decrementAndGet() <= 0) {
          wave2ClockBarrier.complete(Unit)
        }
        10_000L
      },
    )
    val results = kotlinx.coroutines.coroutineScope {
      // Wave 1: ensure every endpoint has entered the fake API barrier and registered inFlight state.
      val d1 = async { repo.getMatchDetail("eng.1", "ev_coal_1", forceRefresh = false) }
      val s1 = async { repo.getLeagueStandings("eng.1", forceRefresh = false) }
      val l1 = async { repo.getLeagueSeasonMatches("eng.1", forceRefresh = false) }
      val t1 = async { repo.getTeamSeasonMatches(teamId = "359", hintLeagueSlug = "eng.1", teamName = "Arsenal", forceRefresh = false) }
      val m1 = async { repo.getMatchesForDate(MatchDay(2026, 12, 22), forceRefresh = false) }
      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        kotlinx.coroutines.withTimeout(5_000L) {
          summaryEntered.await()
          standingsEntered.await()
          leagueSeasonEntered.await()
          teamScheduleEntered.await()
          monthBoardEntered.await()
        }
      }

      // While gate is closed, all 5 first calls are suspended at the barrier.
      assertEquals(1, summaryCalls.get())
      assertEquals(1, standingsCalls.get())
      assertEquals(1, monthBoardCalls.get())

      // Wave 2: wait deterministically until wave-2 callers enter the repository's freshness checks
      // (s2: 1, l2: 1, t2: 1, m2: 2 clock() reads) before opening the gate.
      trackWave2Clock.set(true)
      val d2 = async { repo.getMatchDetail("eng.1", "ev_coal_1", forceRefresh = false) }
      val s2 = async { repo.getLeagueStandings("eng.1", forceRefresh = false) }
      val l2 = async { repo.getLeagueSeasonMatches("eng.1", forceRefresh = false) }
      val t2 = async { repo.getTeamSeasonMatches(teamId = "359", hintLeagueSlug = "eng.1", teamName = "Arsenal", forceRefresh = false) }
      val m2 = async { repo.getMatchesForDate(MatchDay(2026, 12, 22), forceRefresh = false) }
      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        kotlinx.coroutines.withTimeout(5_000L) {
          wave2ClockBarrier.await()
        }
      }
      trackWave2Clock.set(false)

      gate.complete(Unit)
      listOf(d1.await(), d2.await(), s1.await(), s2.await(), l1.await(), l2.await(), t1.await(), t2.await(), m1.await(), m2.await())
    }

    assertTrue(results.all { it.isSuccess })
    assertEquals("Concurrent getMatchDetail must coalesce to 1 summary call", 1, summaryCalls.get())
    assertEquals("Concurrent getLeagueStandings must coalesce to 1 standings call", 1, standingsCalls.get())
    val singleLeagueCalls = leagueSeasonCalls.get()
    leagueSeasonCalls.set(0)
    repo.clearSessionCache()
    repo.getLeagueSeasonMatches("eng.1", forceRefresh = true).getOrThrow()
    val singleCallerLeagueCalls = leagueSeasonCalls.get()
    assertEquals("Concurrent getLeagueSeasonMatches must issue same calls as 1 caller", singleCallerLeagueCalls, singleLeagueCalls)
    assertTrue("Concurrent getTeamSeasonMatches should execute 1 pair of schedule calls (<=2), got ${teamScheduleCalls.get()}", teamScheduleCalls.get() in 1..2)
    assertEquals("Concurrent getMatchesForDate must coalesce to 1 scoreboard call", 1, monthBoardCalls.get())
  }

  @Test
  fun `refreshTodayAndLive issues single all-today and all-yesterday requests, updates live score, and preserves ResponseMeta fetchedAtMs`() = runTest {
    val today = MatchDay(2026, 12, 21)
    val yesterday = today.plusDays(-1)
    val todayParam = today.toApiDateParam()
    val yesterdayParam = yesterday.toApiDateParam()
    var step = 0
    val todayCalls = java.util.concurrent.atomic.AtomicInteger(0)
    val yesterdayCalls = java.util.concurrent.atomic.AtomicInteger(0)

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        return when (dates) {
          todayParam -> {
            todayCalls.incrementAndGet()
            val (homeScore, awayScore, ts) = if (step == 0) Triple("1", "0", 10_000L) else Triple("2", "1", 50_000L)
            retrofitRawResponse(
              body = buildScoreboardEvent(
                eventId = "ev_today_live",
                homeScore = homeScore,
                awayScore = awayScore,
                displayClock = if (step == 0) "35'" else "62'",
                clock = if (step == 0) 2100.0 else 3720.0,
                leagueSlug = "eng.1",
                leagueName = "Premier League",
                leagueId = "23",
              ),
              networkCode = 200,
              networkTs = ts,
            )
          }
          yesterdayParam -> {
            yesterdayCalls.incrementAndGet()
            retrofitRawResponse(
              body = buildScoreboardEvent(
                eventId = "ev_yest_live",
                homeScore = "0",
                awayScore = "0",
                displayClock = "88'",
                clock = 5280.0,
                leagueSlug = "esp.1",
                leagueName = "LaLiga",
                leagueId = "15",
              ),
              networkCode = 200,
              networkTs = if (step == 0) 11_000L else 51_000L,
            )
          }
          else -> retrofit2.Response.success(EspnScoreboardResponse())
        }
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

    var nowMs = 90_000L
    val repo = FootballRepository(
      api = FakeEspnSoccerApi(),
      scores365Api = null,
      rawApi = rawApi,
      clock = { nowMs },
    )

    val first = repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true).getOrThrow()
    assertEquals(1, todayCalls.get())
    assertEquals(1, yesterdayCalls.get())
    assertEquals(1, first.todayMatches.size)
    assertEquals(2, first.liveMatches.size)
    assertEquals(1, first.todayMatches.single().homeTeam.score)
    assertEquals("ResponseMeta fetchedAtMs must not be overwritten by repo clock", 10_000L, first.todayMatches.single().fetchedAtMs)

    step = 1
    nowMs = 135_000L
    val second = repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true).getOrThrow()
    assertEquals(2, todayCalls.get())
    assertEquals(2, yesterdayCalls.get())
    val updatedToday = second.todayMatches.single()
    assertEquals(2, updatedToday.homeTeam.score)
    assertEquals(1, updatedToday.awayTeam.score)
    assertEquals(50_000L, updatedToday.fetchedAtMs)

    // Both today cache and live snapshot are synchronized and fresh
    val cachedToday = repo.getCachedMatchesForDate(today).orEmpty()
    val cachedLive = repo.getCachedLiveMatches().orEmpty()
    assertEquals(2, cachedToday.single().homeTeam.score)
    assertEquals(2, cachedLive.first { it.id == "ev_today_live" }.homeTeam.score)
  }

  @Test
  fun `isMatchDetailFresh invalidates cached detail when matchByIdCache holds newer LIVE state`() = runTest {
    var step = 0
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String) =
        retrofitRawResponse(
          body = buildScoreboardEvent(
            eventId = "ev_detail_sync",
            homeScore = if (step == 0) "1" else "2",
            awayScore = "1",
            state = "in",
            statusName = "STATUS_SECOND_HALF",
            displayClock = if (step == 0) "55'" else "78'",
            clock = if (step == 0) 3300.0 else 4680.0,
            leagueSlug = "eng.1",
            leagueName = "Premier League",
            leagueId = "23",
          ),
          networkCode = 200,
          networkTs = if (step == 0) 10_000L else 25_000L,
        )

      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) =
        retrofit2.Response.success(EspnScoreboardResponse())

      override suspend fun getMatchSummary(league: String, eventId: String) =
        retrofitRawResponse(
          body = EspnMatchSummaryResponse(
            header = EspnSummaryHeaderDto(
              id = "ev_detail_sync",
              league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
              competitions = listOf(
                EspnCompetitionDto(
                  id = "ev_detail_sync",
                  date = "2026-12-21T17:00Z",
                  status = EspnStatusDto(
                    clock = 3300.0,
                    displayClock = "55'",
                    type = EspnStatusTypeDto(state = "in", name = "STATUS_SECOND_HALF"),
                  ),
                  competitors = listOf(
                    EspnCompetitorDto(homeAway = "home", score = "1", team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                    EspnCompetitorDto(homeAway = "away", score = "1", team = EspnTeamDto(id = "20", displayName = "Chelsea")),
                  ),
                ),
              ),
            ),
          ),
          url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/summary?event=$eventId",
          networkCode = 200,
          networkTs = 10_000L,
        )

      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) =
        retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) =
        retrofit2.Response.success(EspnStandingsResponse())
    }

    var nowMs = 15_000L
    val repo = FootballRepository(
      api = FakeEspnSoccerApi(),
      scores365Api = null,
      rawApi = rawApi,
      clock = { nowMs },
    )

    repo.getMatchDetail("eng.1", "ev_detail_sync", forceRefresh = true).getOrThrow()
    assertTrue("Newly fetched detail must be fresh within 25s", repo.isMatchDetailFresh("ev_detail_sync", ttlMs = 25_000L))

    // Scoreboard advances score to 2-1 while detail cache still holds 1-1
    step = 1
    nowMs = 26_000L
    repo.refreshLiveMatches(MatchDay(2026, 12, 21)).getOrThrow()

    assertFalse(
      "Detail cache holding stale 1-1 must be invalidated once matchByIdCache has newer 2-1 LIVE state",
      repo.isMatchDetailFresh("ev_detail_sync", ttlMs = 25_000L),
    )
  }

  @Test
  fun `refreshTodayAndLive does not regress newer LIVE score when older request finishes later`() = runTest {
    val today = MatchDay.today()
    val todayParam = today.toApiDateParam()
    val olderStarted = CompletableDeferred<Unit>()
    val releaseOlder = CompletableDeferred<Unit>()
    val callSeq = java.util.concurrent.atomic.AtomicInteger(0)

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        if (dates != todayParam) {
          return retrofitRawResponse(body = EspnScoreboardResponse(), networkCode = 200, networkTs = 50_000L)
        }
        val n = callSeq.incrementAndGet()
        return if (n == 1) {
          olderStarted.complete(Unit)
          releaseOlder.await()
          retrofitRawResponse(
            body = buildScoreboardEvent(
              eventId = "ev_race_score",
              homeScore = "1",
              awayScore = "0",
              state = "in",
              statusName = "STATUS_FIRST_HALF",
              displayClock = "35'",
              clock = 2100.0,
              leagueSlug = "all",
              leagueName = "All",
              leagueId = "0",
            ),
            networkCode = 200,
            networkTs = 10_000L,
          )
        } else {
          retrofitRawResponse(
            body = buildScoreboardEvent(
              eventId = "ev_race_score",
              homeScore = "2",
              awayScore = "1",
              state = "in",
              statusName = "STATUS_SECOND_HALF",
              displayClock = "72'",
              clock = 4320.0,
              leagueSlug = "eng.1",
              leagueName = "Premier League",
              leagueId = "23",
            ),
            networkCode = 200,
            networkTs = 50_000L,
          )
        }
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

    var nowMs = 60_000L
    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { nowMs })

    coroutineScope {
      val olderJob = async { repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true) }
      olderStarted.await()

      // Newer request completes BEFORE older request finishes
      nowMs = 61_000L
      val newerRes = repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true).getOrThrow()
      assertEquals(2, newerRes.todayMatches.single().homeTeam.score)
      assertEquals("eng.1", newerRes.todayMatches.single().leagueSlug)

      // Now older request finishes late
      nowMs = 62_000L
      releaseOlder.complete(Unit)
      val olderRes = olderJob.await().getOrThrow()

      assertEquals(2, olderRes.todayMatches.single().homeTeam.score)
      assertEquals(1, olderRes.todayMatches.single().awayTeam.score)
      assertEquals(50_000L, olderRes.todayMatches.single().fetchedAtMs)
      assertEquals("eng.1", olderRes.todayMatches.single().leagueSlug)
      assertEquals(2, repo.getCachedMatchesForDate(today)?.single()?.homeTeam?.score)
      assertEquals(2, repo.getCachedLiveMatches()?.single()?.homeTeam?.score)
      assertEquals(2, repo.getCachedMatch("ev_race_score")?.homeTeam?.score)
    }
  }

  @Test
  fun `stale UPCOMING response after newer LIVE does not revert match or delete it from live snapshot`() = runTest {
    val today = MatchDay.today()
    val todayParam = today.toApiDateParam()
    var mode = "live"

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        if (dates != todayParam) {
          return retrofitRawResponse(
            body = EspnScoreboardResponse(),
            networkCode = 200,
            networkTs = if (mode == "live") 50_000L else 10_000L,
          )
        }
        return if (mode == "live") {
          retrofitRawResponse(
            body = buildScoreboardEvent(
              eventId = "ev_no_revert",
              homeScore = "1",
              awayScore = "0",
              state = "in",
              statusName = "STATUS_FIRST_HALF",
              displayClock = "22'",
              clock = 1320.0,
              leagueSlug = "eng.1",
              leagueName = "Premier League",
              leagueId = "23",
            ),
            networkCode = 200,
            networkTs = 50_000L,
          )
        } else {
          retrofitRawResponse(
            body = buildScoreboardEvent(
              eventId = "ev_no_revert",
              homeScore = "0",
              awayScore = "0",
              state = "pre",
              statusName = "STATUS_SCHEDULED",
              displayClock = "",
              clock = 0.0,
              leagueSlug = "all",
              leagueName = "All",
              leagueId = "0",
            ),
            networkCode = 200,
            networkTs = 10_000L,
          )
        }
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

    var nowMs = 60_000L
    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { nowMs })

    // Newer LIVE arrives first
    val first = repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true).getOrThrow()
    assertEquals(MatchStatus.LIVE, first.liveMatches.single().status)
    assertEquals(1, first.liveMatches.single().homeTeam.score)

    // Stale UPCOMING arrives via refreshTodayAndLive AND refreshLiveMatches
    mode = "stale_pre"
    nowMs = 90_000L
    val afterTodayLive = repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true).getOrThrow()
    assertEquals(MatchStatus.LIVE, afterTodayLive.todayMatches.single().status)
    assertEquals(MatchStatus.LIVE, afterTodayLive.liveMatches.single().status)
    assertEquals(1, afterTodayLive.liveMatches.single().homeTeam.score)
    assertEquals("eng.1", afterTodayLive.liveMatches.single().leagueSlug)

    val afterRefreshLive = repo.refreshLiveMatches(today).getOrThrow()
    assertEquals(MatchStatus.LIVE, afterRefreshLive.single().status)
    assertEquals(MatchStatus.LIVE, repo.getCachedLiveMatches()?.single()?.status)
    assertEquals(1, repo.getCachedLiveMatches()?.single()?.homeTeam?.score)
  }

  @Test
  fun `stale empty response and failed yesterday feed do not drop existing LIVE carryover match`() = runTest {
    val today = MatchDay.today()
    val yesterday = today.plusDays(-1)
    val yesterdayParam = yesterday.toApiDateParam()
    var scenario = "initial"

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        return when (scenario) {
          "initial" -> {
            if (dates == yesterdayParam) {
              retrofitRawResponse(
                body = buildScoreboardEvent(
                  eventId = "ev_carry_live",
                  homeScore = "3",
                  awayScore = "2",
                  state = "in",
                  statusName = "STATUS_SECOND_HALF",
                  displayClock = "88'",
                  clock = 5280.0,
                  leagueSlug = "esp.1",
                  leagueName = "LaLiga",
                  leagueId = "15",
                ),
                networkCode = 200,
                networkTs = 50_000L,
              )
            } else {
              retrofitRawResponse(body = EspnScoreboardResponse(), networkCode = 200, networkTs = 50_000L)
            }
          }
          "stale_empty" -> retrofitRawResponse(body = EspnScoreboardResponse(), networkCode = 200, networkTs = 10_000L)
          else -> {
            if (dates == yesterdayParam) {
              throw java.io.IOException("yesterday down")
            } else {
              retrofitRawResponse(body = EspnScoreboardResponse(), networkCode = 200, networkTs = 80_000L)
            }
          }
        }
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

    var nowMs = 60_000L
    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { nowMs })

    val initial = repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true).getOrThrow()
    assertEquals(1, initial.liveMatches.size)
    assertEquals("ev_carry_live", initial.liveMatches.single().id)

    // Older empty response must NOT delete the LIVE match from live snapshot
    scenario = "stale_empty"
    nowMs = 70_000L
    val afterStaleEmpty = repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true).getOrThrow()
    assertEquals(1, afterStaleEmpty.liveMatches.size)
    assertEquals("ev_carry_live", afterStaleEmpty.liveMatches.single().id)

    // Yesterday failing while today succeeds must NOT drop carryover LIVE match
    scenario = "yesterday_fail"
    nowMs = 90_000L
    val afterYesterdayFail = repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true).getOrThrow()
    assertEquals(1, afterYesterdayFail.liveMatches.size)
    assertEquals("ev_carry_live", afterYesterdayFail.liveMatches.single().id)
    assertEquals(3, afterYesterdayFail.liveMatches.single().homeTeam.score)
  }

  @Test
  fun `concurrent dateCache and cachedLiveSnapshot updates preserve newer matches from both requests`() = runTest {
    val today = MatchDay.today()
    val todayParam = today.toApiDateParam()
    val d1Entered = CompletableDeferred<Unit>()
    val d2Entered = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
    val seq = java.util.concurrent.atomic.AtomicInteger(0)

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        if (dates != todayParam) {
          return retrofitRawResponse(body = EspnScoreboardResponse(), networkCode = 200, networkTs = 50_000L)
        }
        if (league == "eng.1") {
          return retrofitRawResponse(
            body = EspnScoreboardResponse(
              events = listOf(
                buildScoreboardEvent("ev_a", "1", "0", "in", "STATUS_FIRST_HALF", "20'", 1200.0, "eng.1", "Premier League", "23").events!!.single().copy(
                  league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
                ),
              ),
            ),
            networkCode = 200,
            networkTs = 65_000L,
          )
        }
        if (league == "esp.1") {
          return retrofitRawResponse(
            body = EspnScoreboardResponse(
              events = listOf(
                buildScoreboardEvent("ev_b", "1", "1", "in", "STATUS_SECOND_HALF", "70'", 4200.0, "esp.1", "LaLiga", "15").events!!.single().copy(
                  league = EspnLeagueDto(id = "15", name = "LaLiga", slug = "esp.1"),
                ),
              ),
            ),
            networkCode = 200,
            networkTs = 65_000L,
          )
        }
        if (league != "all") {
          return retrofitRawResponse(body = EspnScoreboardResponse(), networkCode = 200, networkTs = 50_000L)
        }
        val n = seq.incrementAndGet()
        if (n == 1) d1Entered.complete(Unit) else d2Entered.complete(Unit)
        release.await()
        return if (n == 1) {
          retrofitRawResponse(
            body = EspnScoreboardResponse(
              events = listOf(
                buildScoreboardEvent("ev_a", "2", "0", "in", "STATUS_SECOND_HALF", "60'", 3600.0, "eng.1", "Premier League", "23").events!!.single().copy(
                  league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
                ),
                buildScoreboardEvent("ev_b", "0", "0", "in", "STATUS_FIRST_HALF", "10'", 600.0, "esp.1", "LaLiga", "15").events!!.single().copy(
                  league = EspnLeagueDto(id = "15", name = "LaLiga", slug = "esp.1"),
                ),
              ),
            ),
            networkCode = 200,
            networkTs = 60_000L,
          )
        } else {
          retrofitRawResponse(
            body = EspnScoreboardResponse(
              events = listOf(
                buildScoreboardEvent("ev_a", "1", "0", "in", "STATUS_FIRST_HALF", "20'", 1200.0, "all", "All", "0").events!!.single().copy(
                  league = EspnLeagueDto(id = "0", name = "All", slug = "all"),
                ),
                buildScoreboardEvent("ev_b", "1", "1", "in", "STATUS_SECOND_HALF", "70'", 4200.0, "esp.1", "LaLiga", "15").events!!.single().copy(
                  league = EspnLeagueDto(id = "15", name = "LaLiga", slug = "esp.1"),
                ),
              ),
            ),
            networkCode = 200,
            networkTs = 65_000L,
          )
        }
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

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { 70_000L })

    val res = coroutineScope {
      val d1 = async { repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true) }
      val d2 = async { repo.refreshLiveMatches(today) }
      d1Entered.await()
      d2Entered.await()
      release.complete(Unit)
      d1.await().getOrThrow() to d2.await().getOrThrow()
    }

    assertTrue(res.first.todayMatches.size == 2)
    val cachedToday = repo.getCachedMatchesForDate(today).orEmpty().associateBy { it.id }
    val cachedLive = repo.getCachedLiveMatches().orEmpty().associateBy { it.id }
    assertEquals(1, cachedToday["ev_b"]?.homeTeam?.score)
    assertEquals(1, cachedToday["ev_b"]?.awayTeam?.score)
    assertEquals(1, cachedLive["ev_b"]?.homeTeam?.score)
    assertEquals("ev_a must keep specific league eng.1", "eng.1", cachedToday["ev_a"]?.leagueSlug)
  }

  @Test
  fun `getMatchDetail does not overwrite newer matchByIdCache with stale or unknown timestamp and isMatchDetailFresh rejects zero timestamp`() = runTest {
    val today = MatchDay.today()
    var summaryTs = 10_000L
    var summaryScore = "0"
    var summaryLeague = "all"

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String) =
        retrofitRawResponse(
          body = buildScoreboardEvent(
            eventId = "ev_detail_protect",
            homeScore = "3",
            awayScore = "1",
            state = "in",
            statusName = "STATUS_SECOND_HALF",
            displayClock = "80'",
            clock = 4800.0,
            leagueSlug = "eng.1",
            leagueName = "Premier League",
            leagueId = "23",
          ),
          networkCode = 200,
          networkTs = 50_000L,
        )

      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) =
        retrofit2.Response.success(EspnScoreboardResponse())

      override suspend fun getMatchSummary(league: String, eventId: String) =
        retrofitRawResponse(
          body = EspnMatchSummaryResponse(
            header = EspnSummaryHeaderDto(
              id = eventId,
              league = EspnLeagueDto(id = if (summaryLeague == "all") "0" else "23", name = summaryLeague, slug = summaryLeague),
              competitions = listOf(
                EspnCompetitionDto(
                  id = eventId,
                  date = "2026-12-21T17:00Z",
                  status = EspnStatusDto(clock = 1200.0, displayClock = "20'", type = EspnStatusTypeDto(state = "in", name = "STATUS_FIRST_HALF")),
                  competitors = listOf(
                    EspnCompetitorDto(homeAway = "home", score = summaryScore, team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                    EspnCompetitorDto(homeAway = "away", score = "0", team = EspnTeamDto(id = "20", displayName = "Chelsea")),
                  ),
                ),
              ),
            ),
          ),
          url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/summary?event=$eventId",
          networkCode = 200,
          networkTs = summaryTs,
        )

      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) =
        retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) =
        retrofit2.Response.success(EspnStandingsResponse())
    }

    var nowMs = 60_000L
    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { nowMs })

    // Populate newer 3-1 LIVE scoreboard state at t=50_000
    repo.refreshLiveMatches(today).getOrThrow()
    assertEquals(3, repo.getCachedMatch("ev_detail_protect")?.homeTeam?.score)

    // 1. Stale summary (t=10_000, score 0-0, league "all") MUST NOT overwrite newer 3-1 / eng.1
    val staleDetail = repo.getMatchDetail("eng.1", "ev_detail_protect", forceRefresh = true).getOrThrow()
    assertEquals(3, staleDetail.match.homeTeam.score)
    assertEquals("eng.1", staleDetail.match.leagueSlug)
    assertEquals(3, repo.getCachedMatch("ev_detail_protect")?.homeTeam?.score)
    assertEquals("eng.1", repo.getCachedMatch("ev_detail_protect")?.leagueSlug)

    // 2. Unknown timestamp (0L) summary MUST NOT overwrite newer timestamped matchByIdCache and MUST NOT invent freshness
    summaryTs = 0L
    summaryScore = "0"
    val unknownDetail = repo.getMatchDetail("eng.1", "ev_detail_protect", forceRefresh = true).getOrThrow()
    assertEquals(0L, unknownDetail.match.fetchedAtMs)
    assertEquals(0L, unknownDetail.match.clockFetchedAtMs)
    assertEquals("eng.1", unknownDetail.match.leagueSlug)
    assertEquals(3, repo.getCachedMatch("ev_detail_protect")?.homeTeam?.score)
    assertEquals(50_000L, repo.getCachedMatch("ev_detail_protect")?.fetchedAtMs)

    // Separate event with cached detail fetchedAtMs=0L while matchByIdCache has fetchedAtMs=50_000L
    val bareApi = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String) = EspnStandingsResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse(
        header = EspnSummaryHeaderDto(
          id = eventId,
          league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
          competitions = listOf(
            EspnCompetitionDto(
              id = eventId,
              date = "2026-12-21T17:00Z",
              status = EspnStatusDto(clock = 4800.0, displayClock = "80'", type = EspnStatusTypeDto(state = "in", name = "STATUS_SECOND_HALF")),
              competitors = listOf(
                EspnCompetitorDto(homeAway = "home", score = "3", team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                EspnCompetitorDto(homeAway = "away", score = "1", team = EspnTeamDto(id = "20", displayName = "Chelsea")),
              ),
            ),
          ),
        ),
      )
    }
    val bareRepo = FootballRepository(api = bareApi, scores365Api = null, rawApi = null, clock = { nowMs })
    bareRepo.getMatchDetail("eng.1", "ev_zero_ts", forceRefresh = true).getOrThrow()
    assertEquals(0L, bareRepo.getCachedMatchDetail("ev_zero_ts")?.match?.fetchedAtMs)

    // Inject timestamped newer match via a rawApi-backed refresh on same ID? Better: use rawApi returning 0L on summary and 50_000L on scoreboard with same score
    var returnZeroSummary = true
    val rawZeroApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String) =
        retrofitRawResponse(
          body = buildScoreboardEvent("ev_zero_check", "3", "1", "in", "STATUS_SECOND_HALF", "80'", 4800.0, "eng.1", "Premier League", "23"),
          networkCode = 200,
          networkTs = 50_000L,
        )
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) =
        retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getMatchSummary(league: String, eventId: String) =
        retrofitRawResponse(
          body = EspnMatchSummaryResponse(
            header = EspnSummaryHeaderDto(
              id = eventId,
              league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
              competitions = listOf(
                EspnCompetitionDto(
                  id = eventId,
                  date = "2026-12-21T17:00Z",
                  status = EspnStatusDto(clock = 4800.0, displayClock = "80'", type = EspnStatusTypeDto(state = "in", name = "STATUS_SECOND_HALF")),
                  competitors = listOf(
                    EspnCompetitorDto(homeAway = "home", score = "3", team = EspnTeamDto(id = "10", displayName = "Arsenal")),
                    EspnCompetitorDto(homeAway = "away", score = "1", team = EspnTeamDto(id = "20", displayName = "Chelsea")),
                  ),
                ),
              ),
            ),
          ),
          url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/summary?event=$eventId",
          networkCode = 200,
          networkTs = if (returnZeroSummary) 0L else 55_000L,
        )
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) =
        retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) =
        retrofit2.Response.success(EspnStandingsResponse())
    }
    val zeroRepo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawZeroApi, clock = { nowMs })
    zeroRepo.getMatchDetail("eng.1", "ev_zero_check", forceRefresh = true).getOrThrow()
    assertEquals(0L, zeroRepo.getCachedMatchDetail("ev_zero_check")?.match?.fetchedAtMs)
    zeroRepo.refreshLiveMatches(today).getOrThrow()
    assertFalse(
      "Detail with unknown fetchedAtMs=0L must NOT appear fresh against timestamped matchByIdCache entry",
      zeroRepo.isMatchDetailFresh("ev_zero_check", ttlMs = 30_000L),
    )
    returnZeroSummary = false
    zeroRepo.getMatchDetail("eng.1", "ev_zero_check", forceRefresh = true).getOrThrow()
    assertTrue(zeroRepo.isMatchDetailFresh("ev_zero_check", ttlMs = 30_000L))
  }

  @Test
  fun `runCoalesced cancelling first caller keeps shared request alive for second caller`() = runTest {
    val today = MatchDay.today()
    val todayParam = today.toApiDateParam()
    val started = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
    val cancelledFlag = java.util.concurrent.atomic.AtomicBoolean(false)
    val calls = java.util.concurrent.atomic.AtomicInteger(0)

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        if (dates != todayParam) {
          return retrofitRawResponse(body = EspnScoreboardResponse(), networkCode = 200, networkTs = 20_000L)
        }
        calls.incrementAndGet()
        started.complete(Unit)
        try {
          release.await()
        } catch (e: kotlinx.coroutines.CancellationException) {
          cancelledFlag.set(true)
          throw e
        }
        return retrofitRawResponse(
          body = buildScoreboardEvent("ev_coal", "2", "2", "in", "STATUS_SECOND_HALF", "75'", 4500.0, "eng.1", "Premier League", "23"),
          networkCode = 200,
          networkTs = 20_000L,
        )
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

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { 25_000L })

    coroutineScope {
      val caller1 = async { repo.refreshTodayAndLive(referenceToday = today, forceRefresh = false) }
      started.await()
      val caller2 = async { repo.refreshTodayAndLive(referenceToday = today, forceRefresh = false) }
      val deadline = System.nanoTime() + 5_000_000_000L
      while (repo.activeTodayAndLiveWaiterCount(today) < 2) {
        assertTrue("Timed out waiting for caller2 to join coalesced request", System.nanoTime() < deadline)
        yield()
        Thread.yield()
      }

      // Cancel ONLY caller 1 AFTER caller 2 explicitly joined; caller 2 MUST still succeed!
      caller1.cancel()
      release.complete(Unit)

      val caller2Result = caller2.await().getOrThrow()
      assertEquals(1, calls.get())
      assertFalse("Shared request must not be cancelled while caller2 waits", cancelledFlag.get())
      assertEquals("ev_coal", caller2Result.todayMatches.single().id)
      assertEquals(2, caller2Result.todayMatches.single().homeTeam.score)
      assertFalse("In-flight map must be cleaned up after completion", repo.hasInFlightTodayAndLive(today))
    }
  }

  @Test
  fun `recommendedDetailTtlMs assigns slow recheck TTLs to POSTPONED ABANDONED and moderate TTL to SUSPENDED`() {
    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, clock = { 100_000L })
    fun detailWithStatus(status: MatchStatus) = MatchDetailData(
      match = MatchItem(
        id = "ev_${status.name}",
        leagueSlug = "eng.1",
        leagueName = "Premier League",
        leagueArabicName = "الدوري الإنجليزي",
        leagueLogoUrl = null,
        dateIso = "2026-12-21T17:00Z",
        epochMillis = 100_000L,
        kickoffTimeFormatted = "17:00",
        status = status,
        statusCode = status.name,
        minuteDisplay = "",
        venueName = null,
        venueCity = null,
        homeTeam = TeamInfo("1", "A", "أ", "A", null, null, false, null),
        awayTeam = TeamInfo("2", "B", "ب", "B", null, null, false, null),
      ),
      stats = emptyList(),
      events = emptyList(),
      homeLineup = emptyList(),
      awayLineup = emptyList(),
      formationHome = null,
      formationAway = null,
      attendance = null,
      roundLabel = null,
      refereeName = null,
      commentatorName = null,
      broadcasters = emptyList(),
      homeFormString = null,
      awayFormString = null,
      homeRecentGames = emptyList(),
      awayRecentGames = emptyList(),
    )

    assertEquals(30 * 60_000L, repo.recommendedDetailTtlMs(detailWithStatus(MatchStatus.FINISHED)))
    assertEquals(30 * 60_000L, repo.recommendedDetailTtlMs(detailWithStatus(MatchStatus.CANCELED)))
    assertEquals(4 * 60_000L, repo.recommendedDetailTtlMs(detailWithStatus(MatchStatus.POSTPONED)))
    assertEquals(5 * 60_000L, repo.recommendedDetailTtlMs(detailWithStatus(MatchStatus.ABANDONED)))
    assertEquals(50_000L, repo.recommendedDetailTtlMs(detailWithStatus(MatchStatus.SUSPENDED)))
    assertEquals(25_000L, repo.recommendedDetailTtlMs(detailWithStatus(MatchStatus.LIVE)))
  }

  @Test
  fun `getLeagueSeasonMatches does not overwrite newer LIVE match in matchByIdCache with older season snapshot`() = runTest {
    val today = MatchDay.today()
    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String) =
        retrofitRawResponse(
          body = buildScoreboardEvent(
            eventId = "ev_season_protect",
            homeScore = "3",
            awayScore = "2",
            state = "in",
            statusName = "STATUS_SECOND_HALF",
            displayClock = "84'",
            clock = 5040.0,
            leagueSlug = "eng.1",
            leagueName = "Premier League",
            leagueId = "23",
          ),
          networkCode = 200,
          networkTs = 80_000L,
        )

      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) =
        retrofitRawResponse(
          body = buildScoreboardEvent(
            eventId = "ev_season_protect",
            homeScore = "0",
            awayScore = "0",
            state = "pre",
            statusName = "STATUS_SCHEDULED",
            displayClock = "",
            clock = 0.0,
            leagueSlug = "eng.1",
            leagueName = "Premier League",
            leagueId = "23",
          ),
          url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/scoreboard",
          networkCode = 200,
          networkTs = 10_000L,
        )

      override suspend fun getMatchSummary(league: String, eventId: String) =
        retrofit2.Response.success(EspnMatchSummaryResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) =
        retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) =
        retrofit2.Response.success(EspnStandingsResponse())
    }

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { 90_000L })
    repo.refreshLiveMatches(today).getOrThrow()
    assertEquals(MatchStatus.LIVE, repo.getCachedMatch("ev_season_protect")?.status)
    assertEquals(3, repo.getCachedMatch("ev_season_protect")?.homeTeam?.score)

    repo.getLeagueSeasonMatches(leagueSlug = "eng.1", forceRefresh = true, onPreliminarySchedule = {}).getOrThrow()

    val afterSeason = repo.getCachedMatch("ev_season_protect")!!
    assertEquals(MatchStatus.LIVE, afterSeason.status)
    assertEquals(3, afterSeason.homeTeam.score)
    assertEquals(2, afterSeason.awayTeam.score)
    assertEquals(80_000L, afterSeason.fetchedAtMs)
  }

  @Test
  fun `concurrent matchByIdCache merges across scoreboard and season preserve newer update`() = runTest {
    val today = MatchDay.today()
    val sbEntered = CompletableDeferred<Unit>()
    val seasonEntered = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        sbEntered.complete(Unit)
        release.await()
        return retrofitRawResponse(
          body = buildScoreboardEvent(
            eventId = "ev_conc_cache",
            homeScore = "2",
            awayScore = "1",
            state = "in",
            statusName = "STATUS_SECOND_HALF",
            displayClock = "70'",
            clock = 4200.0,
            leagueSlug = "eng.1",
            leagueName = "Premier League",
            leagueId = "23",
          ),
          networkCode = 200,
          networkTs = 70_000L,
        )
      }

      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?): retrofit2.Response<EspnScoreboardResponse> {
        seasonEntered.complete(Unit)
        release.await()
        return retrofitRawResponse(
          body = buildScoreboardEvent(
            eventId = "ev_conc_cache",
            homeScore = "0",
            awayScore = "0",
            state = "pre",
            statusName = "STATUS_SCHEDULED",
            displayClock = "",
            clock = 0.0,
            leagueSlug = "all",
            leagueName = "All",
            leagueId = "0",
          ),
          url = "https://site.api.espn.com/apis/site/v2/sports/soccer/$league/scoreboard",
          networkCode = 200,
          networkTs = 20_000L,
        )
      }

      override suspend fun getMatchSummary(league: String, eventId: String) =
        retrofit2.Response.success(EspnMatchSummaryResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) =
        retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) =
        retrofit2.Response.success(EspnStandingsResponse())
    }

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { 80_000L })
    coroutineScope {
      val j1 = async { repo.getMatchesForDate(today, forceRefresh = true) }
      val j2 = async { repo.getLeagueSeasonMatches(leagueSlug = "eng.1", forceRefresh = true) }
      sbEntered.await()
      seasonEntered.await()
      release.complete(Unit)
      j1.await().getOrThrow()
      j2.await().getOrThrow()
    }

    val cached = repo.getCachedMatch("ev_conc_cache")!!
    assertEquals(MatchStatus.LIVE, cached.status)
    assertEquals(2, cached.homeTeam.score)
    assertEquals(1, cached.awayTeam.score)
    assertEquals("eng.1", cached.leagueSlug)
    assertEquals(70_000L, cached.fetchedAtMs)
  }

  @Test
  fun `getMatchesForDate returns final merged list and preserves newer absent LIVE UPCOMING and FINISHED matches`() = runTest {
    val today = MatchDay.today()
    var stalePass = false

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        return if (!stalePass) {
          retrofitRawResponse(
            body = EspnScoreboardResponse(
              events = listOf(
                buildScoreboardEvent("ev_live", "2", "0", "in", "STATUS_SECOND_HALF", "65'", 3900.0, "eng.1", "Premier League", "23").events!!.single().copy(
                  league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
                ),
                buildScoreboardEvent("ev_up", "0", "0", "pre", "STATUS_SCHEDULED", "", 0.0, "esp.1", "LaLiga", "15").events!!.single().copy(
                  league = EspnLeagueDto(id = "15", name = "LaLiga", slug = "esp.1"),
                ),
                buildScoreboardEvent("ev_fin", "1", "1", "post", "STATUS_FULL_TIME", "FT", 5400.0, "ita.1", "Serie A", "12").events!!.single().copy(
                  league = EspnLeagueDto(id = "12", name = "Serie A", slug = "ita.1"),
                ),
              ),
            ),
            networkCode = 200,
            networkTs = 60_000L,
          )
        } else {
          // Older response: lowers ev_live score AND omits ev_up and ev_fin
          retrofitRawResponse(
            body = EspnScoreboardResponse(
              events = listOf(
                buildScoreboardEvent("ev_live", "0", "0", "in", "STATUS_FIRST_HALF", "10'", 600.0, "eng.1", "Premier League", "23").events!!.single().copy(
                  league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
                ),
              ),
            ),
            networkCode = 200,
            networkTs = 20_000L,
          )
        }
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

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { 70_000L })
    val initial = repo.getMatchesForDate(today, forceRefresh = true).getOrThrow()
    assertEquals(3, initial.size)

    stalePass = true
    val returned = repo.getMatchesForDate(today, forceRefresh = true).getOrThrow()
    val cached = repo.getCachedMatchesForDate(today).orEmpty()

    assertEquals("Returned list must match cached final merged list", cached, returned)
    val byId = returned.associateBy { it.id }
    assertEquals(3, byId.size)
    assertEquals(2, byId["ev_live"]?.homeTeam?.score)
    assertEquals(60_000L, byId["ev_live"]?.fetchedAtMs)
    assertEquals(MatchStatus.UPCOMING, byId["ev_up"]?.status)
    assertEquals(MatchStatus.FINISHED, byId["ev_fin"]?.status)
    assertEquals(2, repo.getCachedMatch("ev_live")?.homeTeam?.score)
  }

  @Test
  fun `refreshTodayAndLive preserves newer absent UPCOMING and FINISHED matches on stale response`() = runTest {
    val today = MatchDay.today()
    val todayParam = today.toApiDateParam()
    var stalePass = false

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        if (dates != todayParam) {
          return retrofitRawResponse(body = EspnScoreboardResponse(), networkCode = 200, networkTs = if (!stalePass) 60_000L else 10_000L)
        }
        return if (!stalePass) {
          retrofitRawResponse(
            body = EspnScoreboardResponse(
              events = listOf(
                buildScoreboardEvent("ev_up_keep", "0", "0", "pre", "STATUS_SCHEDULED", "", 0.0, "eng.1", "Premier League", "23").events!!.single().copy(
                  league = EspnLeagueDto(id = "23", name = "Premier League", slug = "eng.1"),
                ),
                buildScoreboardEvent("ev_fin_keep", "2", "1", "post", "STATUS_FULL_TIME", "FT", 5400.0, "esp.1", "LaLiga", "15").events!!.single().copy(
                  league = EspnLeagueDto(id = "15", name = "LaLiga", slug = "esp.1"),
                ),
              ),
            ),
            networkCode = 200,
            networkTs = 60_000L,
          )
        } else {
          retrofitRawResponse(body = EspnScoreboardResponse(), networkCode = 200, networkTs = 10_000L)
        }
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

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { 70_000L })
    val initial = repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true).getOrThrow()
    assertEquals(2, initial.todayMatches.size)

    stalePass = true
    val afterStale = repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true).getOrThrow()
    val byId = afterStale.todayMatches.associateBy { it.id }
    assertEquals(2, byId.size)
    assertEquals(MatchStatus.UPCOMING, byId["ev_up_keep"]?.status)
    assertEquals(MatchStatus.FINISHED, byId["ev_fin_keep"]?.status)
    assertEquals(2, byId["ev_fin_keep"]?.homeTeam?.score)
  }

  @Test
  fun `liveClockSeconds and clockFetchedAtMs stay strictly paired with their source`() = runTest {
    val today = MatchDay.today()
    var step = 0

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        return when (step) {
          0 -> retrofitRawResponse(
            body = buildScoreboardEvent("ev_clock_pair", "1", "0", "in", "STATUS_FIRST_HALF", "30'", 1800.0, "eng.1", "Premier League", "23"),
            networkCode = 200,
            networkTs = 0L, // unknown timestamp with minute 30'
          )
          1 -> retrofitRawResponse(
            body = buildScoreboardEvent("ev_clock_pair", "1", "0", "in", "STATUS_FIRST_HALF", "20'", 1200.0, "eng.1", "Premier League", "23"),
            networkCode = 200,
            networkTs = 50_000L, // positive timestamp, OLDER clock 20'
          )
          else -> retrofitRawResponse(
            body = buildScoreboardEvent("ev_clock_pair", "1", "0", "in", "STATUS_FIRST_HALF", "30'", 1800.0, "eng.1", "Premier League", "23"),
            networkCode = 200,
            networkTs = 55_000L, // positive timestamp, MATCHING clock 30'
          )
        }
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

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { 60_000L })
    repo.refreshLiveMatches(today).getOrThrow()
    assertEquals(1800, repo.getCachedMatch("ev_clock_pair")?.liveClockSeconds)
    assertEquals(0L, repo.getCachedMatch("ev_clock_pair")?.clockFetchedAtMs)

    // Incoming has newer fetchedAtMs=50_000L but older clock 1200s -> existing 1800s MUST stay paired with 0L
    // getMatchesForDate preliminary pass calls mergeMatchIntoConcurrentMap directly with incoming
    step = 1
    repo.getMatchesForDate(today, forceRefresh = true).getOrThrow()
    val afterMismatch = repo.getCachedMatch("ev_clock_pair")!!
    assertEquals(1800, afterMismatch.liveClockSeconds)
    assertEquals(0L, afterMismatch.clockFetchedAtMs)
    assertEquals(0L, afterMismatch.fetchedAtMs)

    // Incoming matches 1800s and "30'" -> mergeMatchIntoConcurrentMap cleanly pairs it with 55_000L
    step = 2
    repo.getMatchesForDate(today, forceRefresh = true).getOrThrow()
    val afterMatch = repo.getCachedMatch("ev_clock_pair")!!
    assertEquals(1800, afterMatch.liveClockSeconds)
    assertEquals(55_000L, afterMatch.clockFetchedAtMs)
  }

  @Test
  fun `runCoalesced cancelling second caller keeps shared request alive for first caller`() = runTest {
    val today = MatchDay.today()
    val todayParam = today.toApiDateParam()
    val started = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
    val cancelledFlag = java.util.concurrent.atomic.AtomicBoolean(false)
    val calls = java.util.concurrent.atomic.AtomicInteger(0)

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        if (dates != todayParam) {
          return retrofitRawResponse(body = EspnScoreboardResponse(), networkCode = 200, networkTs = 20_000L)
        }
        calls.incrementAndGet()
        started.complete(Unit)
        try {
          release.await()
        } catch (e: kotlinx.coroutines.CancellationException) {
          cancelledFlag.set(true)
          throw e
        }
        return retrofitRawResponse(
          body = buildScoreboardEvent("ev_coal_2", "1", "1", "in", "STATUS_SECOND_HALF", "60'", 3600.0, "eng.1", "Premier League", "23"),
          networkCode = 200,
          networkTs = 20_000L,
        )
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

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { 25_000L })
    coroutineScope {
      val caller1 = async { repo.refreshTodayAndLive(referenceToday = today, forceRefresh = false) }
      started.await()
      val caller2 = async { repo.refreshTodayAndLive(referenceToday = today, forceRefresh = false) }
      val deadline = System.nanoTime() + 5_000_000_000L
      while (repo.activeTodayAndLiveWaiterCount(today) < 2) {
        assertTrue("Timed out waiting for caller2 to join", System.nanoTime() < deadline)
        yield()
        Thread.yield()
      }

      caller2.cancel()
      release.complete(Unit)

      val caller1Result = caller1.await().getOrThrow()
      assertEquals(1, calls.get())
      assertFalse(cancelledFlag.get())
      assertEquals("ev_coal_2", caller1Result.todayMatches.single().id)
      assertFalse(repo.hasInFlightTodayAndLive(today))
    }
  }

  @Test
  fun `runCoalesced cancelling all callers cancels shared request and leaks no map entries`() = runTest {
    val today = MatchDay.today()
    val todayParam = today.toApiDateParam()
    val started = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
    val cancelledSignal = CompletableDeferred<Unit>()

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        if (dates != todayParam) {
          return retrofitRawResponse(body = EspnScoreboardResponse(), networkCode = 200, networkTs = 20_000L)
        }
        started.complete(Unit)
        try {
          release.await()
        } catch (e: kotlinx.coroutines.CancellationException) {
          cancelledSignal.complete(Unit)
          throw e
        }
        return retrofitRawResponse(body = EspnScoreboardResponse(), networkCode = 200, networkTs = 20_000L)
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

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { 25_000L })
    coroutineScope {
      val caller1 = async { repo.refreshTodayAndLive(referenceToday = today, forceRefresh = false) }
      started.await()
      val caller2 = async { repo.refreshTodayAndLive(referenceToday = today, forceRefresh = false) }
      val deadline = System.nanoTime() + 5_000_000_000L
      while (repo.activeTodayAndLiveWaiterCount(today) < 2) {
        assertTrue("Timed out waiting for caller2 to join", System.nanoTime() < deadline)
        yield()
        Thread.yield()
      }

      caller1.cancel()
      caller2.cancel()
      cancelledSignal.await()
      assertFalse("No leaked in-flight entry allowed after all callers cancel", repo.hasInFlightTodayAndLive(today))
    }
  }

  @Test
  fun `inFlightScores365Days keeps shared request alive when first caller cancels and cleans up afterwards`() = runTest {
    val dayStr = "24/12/2026"
    val started = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
    val cancelledFlag = java.util.concurrent.atomic.AtomicBoolean(false)
    val calls = java.util.concurrent.atomic.AtomicInteger(0)

    val fake365Api = object : Scores365Api {
      override suspend fun getGamesForDate(startDate: String, endDate: String): Scores365AllScoresResponse {
        calls.incrementAndGet()
        started.complete(Unit)
        try {
          release.await()
        } catch (e: kotlinx.coroutines.CancellationException) {
          cancelledFlag.set(true)
          throw e
        }
        return Scores365AllScoresResponse(
          games = listOf(Scores365GameSummaryDto(id = 999L, startTime = "2026-12-24T20:00:00+03:00")),
        )
      }

      override suspend fun getGameDetails(gameId: Long) = Scores365GameDetailResponse()
    }

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = fake365Api, clock = { 25_000L })
    coroutineScope {
      val c1 = async(Dispatchers.IO) { repo.fetchScores365GamesForDay(fake365Api, dayStr, 25_000L) }
      started.await()
      val c2 = async(Dispatchers.IO) { repo.fetchScores365GamesForDay(fake365Api, dayStr, 25_000L) }
      val deadline = System.nanoTime() + 5_000_000_000L
      while (repo.activeScores365WaiterCount(dayStr) < 2) {
        assertTrue("Timed out waiting for second 365Scores caller to join", System.nanoTime() < deadline)
        yield()
        Thread.yield()
      }

      c1.cancel()
      release.complete(Unit)
      val games = c2.await()
      assertEquals(1, calls.get())
      assertFalse("Cancelling first 365Scores caller must not cancel second caller", cancelledFlag.get())
      assertEquals(999L, games.single().id)
      assertFalse("365Scores in-flight map must be cleaned up", repo.hasInFlightScores365Day(dayStr))
    }
  }

  @Test
  fun `refreshTodayAndLive returns failure when today fails completely even if yesterday succeeds and preserves valid caches`() = runTest {
    val today = MatchDay.today()
    val todayParam = today.toApiDateParam()
    var scenario = "initial"
    var nowMs = 60_000L

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        return when (scenario) {
          "initial" -> {
            if (dates == todayParam) {
              retrofitRawResponse(
                body = buildScoreboardEvent(
                  eventId = "ev_today_keep",
                  homeScore = "1",
                  awayScore = "0",
                  state = "in",
                  statusName = "STATUS_FIRST_HALF",
                  displayClock = "22'",
                  clock = 1320.0,
                  leagueSlug = "eng.1",
                  leagueName = "Premier League",
                  leagueId = "23",
                ),
                networkCode = 200,
                networkTs = 60_000L,
              )
            } else {
              retrofitRawResponse(
                body = buildScoreboardEvent(
                  eventId = "ev_yest_carry",
                  homeScore = "2",
                  awayScore = "1",
                  state = "in",
                  statusName = "STATUS_SECOND_HALF",
                  displayClock = "86'",
                  clock = 5160.0,
                  leagueSlug = "esp.1",
                  leagueName = "LaLiga",
                  leagueId = "15",
                ),
                networkCode = 200,
                networkTs = 60_000L,
              )
            }
          }
          else -> {
            if (dates == todayParam) {
              throw java.io.IOException("today feed down")
            } else {
              retrofitRawResponse(
                body = buildScoreboardEvent(
                  eventId = "ev_yest_carry",
                  homeScore = "3",
                  awayScore = "1",
                  state = "in",
                  statusName = "STATUS_SECOND_HALF",
                  displayClock = "89'",
                  clock = 5340.0,
                  leagueSlug = "esp.1",
                  leagueName = "LaLiga",
                  leagueId = "15",
                ),
                networkCode = 200,
                networkTs = 120_000L,
              )
            }
          }
        }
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

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { nowMs })

    val initial = repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true).getOrThrow()
    assertEquals(1, initial.todayMatches.single().homeTeam.score)
    assertEquals(2, initial.liveMatches.size)

    // Advance past TTL: today fails completely (all + tracked), yesterday succeeds
    scenario = "today_fail_yesterday_ok"
    nowMs = 120_000L
    val partialResult = repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true)
    assertTrue("today complete failure must return Result.failure when forceRefresh = true", partialResult.isFailure)

    // Existing valid today cache must be preserved and NOT marked fresh
    val cachedToday = repo.getCachedMatchesForDate(today)
    org.junit.Assert.assertNotNull(cachedToday)
    assertEquals("ev_today_keep", cachedToday!!.single().id)
    assertEquals(1, cachedToday.single().homeTeam.score)
    assertFalse("dateCache freshness must not advance on today failure", repo.isDateCacheFresh(today, nowMs = nowMs))
    assertFalse("live cache freshness must not advance on today failure", repo.isLiveCacheFresh(nowMs = nowMs))

    // Existing live matches must be preserved, and newer yesterday live update safely merged
    val cachedLiveById = repo.getCachedLiveMatches().orEmpty().associateBy { it.id }
    assertEquals(1, cachedLiveById["ev_today_keep"]?.homeTeam?.score)
    assertEquals(3, cachedLiveById["ev_yest_carry"]?.homeTeam?.score)

    // With no prior cache, even forceRefresh = false must NOT fake empty Result.success when today fails
    val emptyRepo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { nowMs })
    val emptyRepoResult = emptyRepo.refreshTodayAndLive(referenceToday = today, forceRefresh = false)
    assertTrue("missing today cache + today failure must return Result.failure", emptyRepoResult.isFailure)
    assertFalse("live cache freshness must stay false without initial today sync", emptyRepo.isLiveCacheFresh(nowMs = nowMs))
  }

  @Test
  fun `refreshTodayAndLive succeeds when today succeeds even if yesterday fails and keeps carryover live match`() = runTest {
    val today = MatchDay.today()
    val todayParam = today.toApiDateParam()
    var scenario = "initial"
    var nowMs = 60_000L

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        return when (scenario) {
          "initial" -> {
            if (dates == todayParam) {
              retrofitRawResponse(
                body = buildScoreboardEvent(
                  eventId = "ev_today_ok",
                  homeScore = "1",
                  awayScore = "0",
                  state = "in",
                  statusName = "STATUS_FIRST_HALF",
                  displayClock = "30'",
                  clock = 1800.0,
                  leagueSlug = "eng.1",
                  leagueName = "Premier League",
                  leagueId = "23",
                ),
                networkCode = 200,
                networkTs = 60_000L,
              )
            } else {
              retrofitRawResponse(
                body = buildScoreboardEvent(
                  eventId = "ev_yest_keep",
                  homeScore = "2",
                  awayScore = "2",
                  state = "in",
                  statusName = "STATUS_SECOND_HALF",
                  displayClock = "87'",
                  clock = 5220.0,
                  leagueSlug = "esp.1",
                  leagueName = "LaLiga",
                  leagueId = "15",
                ),
                networkCode = 200,
                networkTs = 60_000L,
              )
            }
          }
          else -> {
            if (dates == todayParam) {
              retrofitRawResponse(
                body = buildScoreboardEvent(
                  eventId = "ev_today_ok",
                  homeScore = "2",
                  awayScore = "0",
                  state = "in",
                  statusName = "STATUS_FIRST_HALF",
                  displayClock = "35'",
                  clock = 2100.0,
                  leagueSlug = "eng.1",
                  leagueName = "Premier League",
                  leagueId = "23",
                ),
                networkCode = 200,
                networkTs = 95_000L,
              )
            } else {
              throw java.io.IOException("yesterday feed down")
            }
          }
        }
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

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { nowMs })
    repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true).getOrThrow()

    scenario = "today_ok_yesterday_fail"
    nowMs = 95_000L
    val result = repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true)
    assertTrue("today recovery must succeed even when secondary yesterday feed fails", result.isSuccess)
    val sync = result.getOrThrow()
    assertEquals(2, sync.todayMatches.single().homeTeam.score)
    val liveById = sync.liveMatches.associateBy { it.id }
    assertEquals(2, liveById["ev_today_ok"]?.homeTeam?.score)
    assertEquals(2, liveById["ev_yest_keep"]?.homeTeam?.score)
  }

  @Test
  fun `refreshTodayAndLive returns failure when both today and yesterday fail without clearing valid caches`() = runTest {
    val today = MatchDay.today()
    val todayParam = today.toApiDateParam()
    var scenario = "initial"
    var nowMs = 60_000L

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        if (scenario == "both_fail") {
          throw java.io.IOException("network completely down")
        }
        return if (dates == todayParam) {
          retrofitRawResponse(
            body = buildScoreboardEvent(
              eventId = "ev_today_cached",
              homeScore = "1",
              awayScore = "1",
              state = "in",
              statusName = "STATUS_FIRST_HALF",
              displayClock = "40'",
              clock = 2400.0,
              leagueSlug = "eng.1",
              leagueName = "Premier League",
              leagueId = "23",
            ),
            networkCode = 200,
            networkTs = 60_000L,
          )
        } else {
          retrofitRawResponse(
            body = buildScoreboardEvent(
              eventId = "ev_yest_cached",
              homeScore = "3",
              awayScore = "2",
              state = "in",
              statusName = "STATUS_SECOND_HALF",
              displayClock = "90'",
              clock = 5400.0,
              leagueSlug = "esp.1",
              leagueName = "LaLiga",
              leagueId = "15",
            ),
            networkCode = 200,
            networkTs = 60_000L,
          )
        }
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

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { nowMs })
    repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true).getOrThrow()

    scenario = "both_fail"
    nowMs = 120_000L
    val result = repo.refreshTodayAndLive(referenceToday = today, forceRefresh = true)
    assertTrue("both feeds failing with forceRefresh = true must return Result.failure", result.isFailure)

    assertEquals(1, repo.getCachedMatchesForDate(today).orEmpty().single().homeTeam.score)
    val cachedLiveById = repo.getCachedLiveMatches().orEmpty().associateBy { it.id }
    assertEquals(1, cachedLiveById["ev_today_cached"]?.homeTeam?.score)
    assertEquals(3, cachedLiveById["ev_yest_cached"]?.homeTeam?.score)
    assertFalse("dateCache freshness must not advance on full outage", repo.isDateCacheFresh(today, nowMs = nowMs))
    assertFalse("live cache freshness must not advance on full outage", repo.isLiveCacheFresh(nowMs = nowMs))
  }

  @Test
  fun `getMatchesForDate forceRefresh failure semantics preserve cache and distinguish true vs false`() = runTest {
    val fixedToday = MatchDay(2026, 12, 25)
    val previousDay = fixedToday.plusDays(-1)
    val previousDayParam = previousDay.toApiDateParam()
    var failNetwork = false
    var score = "1"
    var nowMs = 10_000L

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String): retrofit2.Response<EspnScoreboardResponse> {
        if (failNetwork) throw IOException("scoreboard unavailable")
        val isPreviousDay = dates == previousDayParam
        return retrofitRawResponse(
          body = buildScoreboardEvent(
            eventId = if (isPreviousDay) "ev_prev_day" else "ev_h2_date",
            homeScore = if (isPreviousDay) "4" else score,
            awayScore = "0",
            state = if (isPreviousDay) "post" else "in",
            statusName = if (isPreviousDay) "STATUS_FULL_TIME" else "STATUS_FIRST_HALF",
            displayClock = if (isPreviousDay) "FT" else "25'",
            clock = if (isPreviousDay) 5400.0 else 1500.0,
            leagueSlug = "eng.1",
            leagueName = "Premier League",
            leagueId = "23",
          ),
          networkCode = 200,
          networkTs = nowMs,
        )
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

    val repo = FootballRepository(
      api = FakeEspnSoccerApi(),
      scores365Api = null,
      rawApi = rawApi,
      clock = { nowMs },
      todayProvider = { fixedToday },
    )

    // 1. Failure without cache returns Result.failure for both forceRefresh=true and false
    failNetwork = true
    assertTrue(repo.getMatchesForDate(fixedToday, forceRefresh = false).isFailure)
    assertTrue(repo.getMatchesForDate(fixedToday, forceRefresh = true).isFailure)

    // 2. Refresh success populates both today and previous-day caches without mixing
    failNetwork = false
    val initialToday = repo.getMatchesForDate(fixedToday, forceRefresh = true).getOrThrow()
    assertEquals("ev_h2_date", initialToday.single().id)
    assertEquals(1, initialToday.single().homeTeam.score)

    val initialPrevious = repo.getMatchesForDate(previousDay, forceRefresh = true).getOrThrow()
    assertEquals("ev_prev_day", initialPrevious.single().id)
    assertEquals(4, initialPrevious.single().homeTeam.score)

    assertEquals(listOf("ev_h2_date"), repo.getCachedMatchesForDate(fixedToday)?.map { it.id })
    assertEquals(listOf("ev_prev_day"), repo.getCachedMatchesForDate(previousDay)?.map { it.id })

    // 3. Failure WITH cache: forceRefresh=true MUST return Result.failure and keep cache intact
    failNetwork = true
    nowMs = 120_000L
    val forcedFailure = repo.getMatchesForDate(fixedToday, forceRefresh = true)
    assertTrue("forceRefresh=true failure must not fake Result.success(cached)", forcedFailure.isFailure)
    assertEquals(listOf("ev_h2_date"), repo.getCachedMatchesForDate(fixedToday)?.map { it.id })
    assertEquals(1, repo.getCachedMatchesForDate(fixedToday)?.single()?.homeTeam?.score)
    assertFalse("cache freshness for today must not advance on failure", repo.isDateCacheFresh(fixedToday, nowMs = nowMs))
    assertTrue(
      "previous-day cache remains isolated and fresh under 30m non-today TTL",
      repo.isDateCacheFresh(previousDay, nowMs = nowMs),
    )
    assertEquals(listOf("ev_prev_day"), repo.getCachedMatchesForDate(previousDay)?.map { it.id })
    assertEquals(4, repo.getCachedMatchesForDate(previousDay)?.single()?.homeTeam?.score)

    // 4. Failure WITH cache: forceRefresh=false keeps fallback-to-cache behavior
    val fallbackResult = repo.getMatchesForDate(fixedToday, forceRefresh = false)
    assertTrue("forceRefresh=false should fall back to cached matches", fallbackResult.isSuccess)
    assertEquals("ev_h2_date", fallbackResult.getOrThrow().single().id)
    assertEquals(1, fallbackResult.getOrThrow().single().homeTeam.score)

    // 5. Subsequent forceRefresh=true recovery updates today cache without affecting previous day
    failNetwork = false
    score = "2"
    nowMs = 130_000L
    val recovered = repo.getMatchesForDate(fixedToday, forceRefresh = true).getOrThrow()
    assertEquals("ev_h2_date", recovered.single().id)
    assertEquals(2, recovered.single().homeTeam.score)
    assertEquals(listOf("ev_prev_day"), repo.getCachedMatchesForDate(previousDay)?.map { it.id })
    assertEquals(4, repo.getCachedMatchesForDate(previousDay)?.single()?.homeTeam?.score)
  }

  @Test
  fun `getLeagueStandings forceRefresh failure semantics preserve cache and keep HTTP 400 and 404 empty state`() = runTest {
    var mode = "ok"
    var points = 40.0
    var nowMs = 10_000L

    val api = object : EspnSoccerApi {
      override suspend fun getScoreboard(league: String, dates: String) = EspnScoreboardResponse()
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) = EspnScoreboardResponse()
      override suspend fun getMatchSummary(league: String, eventId: String) = EspnMatchSummaryResponse()
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) = EspnTeamScheduleResponse()
      override suspend fun getLeagueStandings(league: String): EspnStandingsResponse {
        return when (mode) {
          "io_error" -> throw IOException("standings timeout")
          "http_500" -> throw HttpException(
            retrofit2.Response.error<EspnStandingsResponse>(500, "err".toResponseBody("text/plain".toMediaType())),
          )
          "http_404" -> throw HttpException(
            retrofit2.Response.error<EspnStandingsResponse>(404, "not found".toResponseBody("text/plain".toMediaType())),
          )
          "http_400" -> throw HttpException(
            retrofit2.Response.error<EspnStandingsResponse>(400, "bad req".toResponseBody("text/plain".toMediaType())),
          )
          else -> EspnStandingsResponse(
            name = "LaLiga",
            children = listOf(
              EspnStandingsChildDto(
                name = "Table",
                standings = EspnStandingsTableDto(
                  entries = listOf(
                    EspnStandingsEntryDto(
                      team = EspnTeamDto(id = "86", displayName = "Real Madrid"),
                      stats = listOf(
                        EspnStandingsStatDto(name = "rank", value = 1.0),
                        EspnStandingsStatDto(name = "points", value = points),
                      ),
                    ),
                  ),
                ),
              ),
            ),
          )
        }
      }
    }

    val repo = FootballRepository(api = api, scores365Api = null, rawApi = null, clock = { nowMs })

    // 1. Failure without cache
    mode = "io_error"
    assertTrue(repo.getLeagueStandings("esp.1", forceRefresh = false).isFailure)
    assertTrue(repo.getLeagueStandings("esp.1", forceRefresh = true).isFailure)

    // 2. HTTP 400 and 404 return clean empty Result.success
    mode = "http_404"
    val empty404 = repo.getLeagueStandings("esp.1", forceRefresh = true)
    assertTrue(empty404.isSuccess)
    assertTrue(empty404.getOrThrow().groups.isEmpty())

    mode = "http_400"
    val empty400 = repo.getLeagueStandings("esp.1", forceRefresh = true)
    assertTrue(empty400.isSuccess)
    assertTrue(empty400.getOrThrow().groups.isEmpty())

    // 3. Refresh success populates cache
    mode = "ok"
    val initial = repo.getLeagueStandings("esp.1", forceRefresh = true).getOrThrow()
    assertEquals(40, initial.groups.single().entries.single().points)

    // 4. IO failure WITH cache: forceRefresh=true fails & keeps cache; forceRefresh=false returns cache
    mode = "io_error"
    nowMs = 600_000L
    assertTrue(repo.getLeagueStandings("esp.1", forceRefresh = true).isFailure)
    assertEquals(40, repo.getCachedLeagueStandings("esp.1")?.groups?.single()?.entries?.single()?.points)
    val ioFallback = repo.getLeagueStandings("esp.1", forceRefresh = false)
    assertTrue(ioFallback.isSuccess)
    assertEquals(40, ioFallback.getOrThrow().groups.single().entries.single().points)

    // 5. HTTP 500 WITH cache: forceRefresh=true fails & keeps cache; forceRefresh=false returns cache
    mode = "http_500"
    assertTrue(repo.getLeagueStandings("esp.1", forceRefresh = true).isFailure)
    assertEquals(40, repo.getCachedLeagueStandings("esp.1")?.groups?.single()?.entries?.single()?.points)
    val http500Fallback = repo.getLeagueStandings("esp.1", forceRefresh = false)
    assertTrue(http500Fallback.isSuccess)
    assertEquals(40, http500Fallback.getOrThrow().groups.single().entries.single().points)

    // 6. Recovery updates cache
    mode = "ok"
    points = 43.0
    nowMs = 610_000L
    val recovered = repo.getLeagueStandings("esp.1", forceRefresh = true).getOrThrow()
    assertEquals(43, recovered.groups.single().entries.single().points)
  }

  @Test
  fun `getTeamSeasonMatches forceRefresh failure semantics preserve cache and distinguish true vs false`() = runTest {
    var failNetwork = false
    var homeScore = 2
    var nowMs = 10_000L

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String) =
        retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getLeagueScoreboard(league: String, dates: String?, limit: Int?) =
        retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getMatchSummary(league: String, eventId: String) =
        retrofit2.Response.success(EspnMatchSummaryResponse())
      override suspend fun getLeagueStandings(league: String) =
        retrofit2.Response.success(EspnStandingsResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?): retrofit2.Response<EspnTeamScheduleResponse> {
        if (failNetwork) throw IOException("team schedule unavailable")
        if (league != "all" || fixture == true) return retrofit2.Response.success(EspnTeamScheduleResponse())
        return retrofitRawResponse(
          body = EspnTeamScheduleResponse(
            events = listOf(
              EspnTeamScheduleEventDto(
                id = "m_h2_team",
                date = "2026-12-25T19:00Z",
                league = EspnLeagueDto(id = "740", name = "LaLiga", slug = "esp.1"),
                competitions = listOf(
                  EspnTeamScheduleCompetitionDto(
                    id = "m_h2_team",
                    status = EspnStatusDto(type = EspnStatusTypeDto(state = "post", completed = true)),
                    competitors = listOf(
                      EspnTeamScheduleCompetitorDto(homeAway = "home", score = EspnScheduleScoreDto(homeScore), team = EspnTeamDto(id = "86", displayName = "Real Madrid")),
                      EspnTeamScheduleCompetitorDto(homeAway = "away", score = EspnScheduleScoreDto(1), team = EspnTeamDto(id = "83", displayName = "Barcelona")),
                    ),
                  ),
                ),
              ),
            ),
          ),
          networkCode = 200,
          networkTs = nowMs,
        )
      }
    }

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { nowMs })

    // 1. Failure without cache
    failNetwork = true
    assertTrue(repo.getTeamSeasonMatches("86", hintLeagueSlug = "esp.1", forceRefresh = false).isFailure)
    assertTrue(repo.getTeamSeasonMatches("86", hintLeagueSlug = "esp.1", forceRefresh = true).isFailure)

    // 2. Refresh success populates cache
    failNetwork = false
    val initial = repo.getTeamSeasonMatches("86", hintLeagueSlug = "esp.1", forceRefresh = true).getOrThrow()
    assertEquals(2, initial.matches.single().homeTeam.score)

    // 3. Failure WITH cache: forceRefresh=true fails & keeps cache; forceRefresh=false falls back to cache
    failNetwork = true
    nowMs = 600_000L
    val forcedFailure = repo.getTeamSeasonMatches("86", hintLeagueSlug = "esp.1", forceRefresh = true)
    assertTrue("forceRefresh=true failure must not fake Result.success(cached)", forcedFailure.isFailure)
    assertEquals(2, repo.getCachedTeamSeason("86")?.matches?.single()?.homeTeam?.score)

    val fallbackResult = repo.getTeamSeasonMatches("86", hintLeagueSlug = "esp.1", forceRefresh = false)
    assertTrue("forceRefresh=false should fall back to cached team schedule", fallbackResult.isSuccess)
    assertEquals(2, fallbackResult.getOrThrow().matches.single().homeTeam.score)

    // 4. Recovery updates cache
    failNetwork = false
    homeScore = 3
    nowMs = 610_000L
    val recovered = repo.getTeamSeasonMatches("86", hintLeagueSlug = "esp.1", forceRefresh = true).getOrThrow()
    assertEquals(3, recovered.matches.single().homeTeam.score)
  }

  @Test
  fun `getLeagueSeasonMatches forceRefresh failure semantics preserve cache and distinguish true vs false`() = runTest {
    var failNetwork = false
    var homeScore = "1"
    var nowMs = 10_000L

    val rawApi = object : com.example.data.remote.EspnSoccerRawApi {
      override suspend fun getScoreboard(league: String, dates: String) =
        retrofit2.Response.success(EspnScoreboardResponse())
      override suspend fun getMatchSummary(league: String, eventId: String) =
        retrofit2.Response.success(EspnMatchSummaryResponse())
      override suspend fun getTeamSchedule(league: String, teamId: String, fixture: Boolean?) =
        retrofit2.Response.success(EspnTeamScheduleResponse())
      override suspend fun getLeagueStandings(league: String) =
        retrofit2.Response.success(EspnStandingsResponse())
      override suspend fun getLeagueScoreboard(
        league: String,
        dates: String?,
        limit: Int?,
      ): retrofit2.Response<EspnScoreboardResponse> {
        if (failNetwork) throw IOException("league season unavailable")
        if (dates != null) return retrofit2.Response.success(EspnScoreboardResponse())
        return retrofitRawResponse(
          body = buildScoreboardEvent(
            eventId = "ev_h2_league",
            homeScore = homeScore,
            awayScore = "0",
            state = "in",
            statusName = "STATUS_FIRST_HALF",
            displayClock = "30'",
            clock = 1800.0,
            leagueSlug = "eng.1",
            leagueName = "Premier League",
            leagueId = "23",
          ),
          networkCode = 200,
          networkTs = nowMs,
        )
      }
    }

    val repo = FootballRepository(api = FakeEspnSoccerApi(), scores365Api = null, rawApi = rawApi, clock = { nowMs })

    // 1. Failure without cache
    failNetwork = true
    assertTrue(repo.getLeagueSeasonMatches("eng.1", forceRefresh = false).isFailure)
    assertTrue(repo.getLeagueSeasonMatches("eng.1", forceRefresh = true).isFailure)

    // 2. Refresh success populates cache
    failNetwork = false
    val initial = repo.getLeagueSeasonMatches("eng.1", forceRefresh = true).getOrThrow()
    assertEquals(1, initial.matches.single().homeTeam.score)

    // 3. Failure WITH cache: forceRefresh=true fails & keeps cache; forceRefresh=false falls back to cache
    failNetwork = true
    nowMs = 600_000L
    val forcedFailure = repo.getLeagueSeasonMatches("eng.1", forceRefresh = true)
    assertTrue("forceRefresh=true failure must not fake Result.success(cached)", forcedFailure.isFailure)
    assertEquals(1, repo.getCachedLeagueSeason("eng.1")?.matches?.single()?.homeTeam?.score)

    val fallbackResult = repo.getLeagueSeasonMatches("eng.1", forceRefresh = false)
    assertTrue("forceRefresh=false should fall back to cached league schedule", fallbackResult.isSuccess)
    assertEquals(1, fallbackResult.getOrThrow().matches.single().homeTeam.score)

    // 4. Recovery updates cache
    failNetwork = false
    homeScore = "4"
    nowMs = 610_000L
    val recovered = repo.getLeagueSeasonMatches("eng.1", forceRefresh = true).getOrThrow()
    assertEquals(4, recovered.matches.single().homeTeam.score)
  }
}
