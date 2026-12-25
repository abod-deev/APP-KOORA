package com.example.data.remote

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface EspnSoccerApi {
  @GET("apis/site/v2/sports/soccer/{league}/scoreboard")
  suspend fun getScoreboard(
    @Path("league") league: String,
    @Query("dates") dates: String,
  ): EspnScoreboardResponse

  @GET("apis/site/v2/sports/soccer/{league}/scoreboard")
  suspend fun getLeagueScoreboard(
    @Path("league") league: String,
    @Query("dates") dates: String? = null,
    @Query("limit") limit: Int? = null,
  ): EspnScoreboardResponse

  @GET("apis/site/v2/sports/soccer/{league}/summary")
  suspend fun getMatchSummary(
    @Path("league") league: String,
    @Query("event") eventId: String,
  ): EspnMatchSummaryResponse

  @GET("apis/site/v2/sports/soccer/{league}/teams/{teamId}/schedule")
  suspend fun getTeamSchedule(
    @Path("league") league: String,
    @Path("teamId") teamId: String,
    @Query("fixture") fixture: Boolean? = null,
  ): EspnTeamScheduleResponse

  @GET("apis/v2/sports/soccer/{league}/standings")
  suspend fun getLeagueStandings(
    @Path("league") league: String,
  ): EspnStandingsResponse
}

interface EspnSoccerRawApi {
  @GET("apis/site/v2/sports/soccer/{league}/scoreboard")
  suspend fun getScoreboard(
    @Path("league") league: String,
    @Query("dates") dates: String,
  ): Response<EspnScoreboardResponse>

  @GET("apis/site/v2/sports/soccer/{league}/scoreboard")
  suspend fun getLeagueScoreboard(
    @Path("league") league: String,
    @Query("dates") dates: String? = null,
    @Query("limit") limit: Int? = null,
  ): Response<EspnScoreboardResponse>

  @GET("apis/site/v2/sports/soccer/{league}/summary")
  suspend fun getMatchSummary(
    @Path("league") league: String,
    @Query("event") eventId: String,
  ): Response<EspnMatchSummaryResponse>

  @GET("apis/site/v2/sports/soccer/{league}/teams/{teamId}/schedule")
  suspend fun getTeamSchedule(
    @Path("league") league: String,
    @Path("teamId") teamId: String,
    @Query("fixture") fixture: Boolean? = null,
  ): Response<EspnTeamScheduleResponse>

  @GET("apis/v2/sports/soccer/{league}/standings")
  suspend fun getLeagueStandings(
    @Path("league") league: String,
  ): Response<EspnStandingsResponse>
}
