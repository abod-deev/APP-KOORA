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

    val repo = FootballRepository(api = api, scores365Api = null)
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
}
