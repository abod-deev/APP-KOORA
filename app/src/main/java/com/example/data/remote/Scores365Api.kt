package com.example.data.remote

import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class Scores365CompetitionDto(
  val id: Long? = null,
  val name: String? = null,
  val nameForURL: String? = null,
  val imageVersion: Int? = null,
  val countryId: Int? = null,
)

@JsonClass(generateAdapter = true)
data class Scores365CompetitionsResponse(
  val competitions: List<Scores365CompetitionDto>? = null,
)

@JsonClass(generateAdapter = true)
data class Scores365AllScoresResponse(
  val games: List<Scores365GameSummaryDto>? = null,
  val competitions: List<Scores365CompetitionDto>? = null,
)

@JsonClass(generateAdapter = true)
data class Scores365GameSummaryDto(
  val id: Long? = null,
  val startTime: String? = null,
  val competitionId: Long? = null,
  val homeCompetitor: Scores365CompetitorDto? = null,
  val awayCompetitor: Scores365CompetitorDto? = null,
)

@JsonClass(generateAdapter = true)
data class Scores365GameDetailResponse(
  val game: Scores365GameDetailDto? = null,
)

@JsonClass(generateAdapter = true)
data class Scores365GameDetailDto(
  val id: Long? = null,
  val homeCompetitor: Scores365CompetitorDto? = null,
  val awayCompetitor: Scores365CompetitorDto? = null,
  val members: List<Scores365RootMemberDto>? = null,
)

@JsonClass(generateAdapter = true)
data class Scores365RootMemberDto(
  val id: Long? = null,
  val name: String? = null,
  val shortName: String? = null,
  val jerseyNumber: Int? = null,
  val nameForURL: String? = null,
)

@JsonClass(generateAdapter = true)
data class Scores365CompetitorDto(
  val id: Long? = null,
  val name: String? = null,
  val nameForURL: String? = null,
  val lineups: Scores365LineupsDto? = null,
)

@JsonClass(generateAdapter = true)
data class Scores365LineupsDto(
  val status: String? = null,
  val formation: String? = null,
  val members: List<Scores365LineupMemberDto>? = null,
)

@JsonClass(generateAdapter = true)
data class Scores365LineupMemberDto(
  val id: Long? = null,
  val status: Int? = null, // 1=Starting, 2=Sub, 3=Missing, 4=Management
  val statusText: String? = null,
  val reason: String? = null,
  val position: Scores365PositionDto? = null,
  val formation: Scores365PositionDto? = null,
  val yardFormation: Scores365YardFormationDto? = null,
  val injury: Scores365AbsenceDetailDto? = null,
  val suspension: Scores365AbsenceDetailDto? = null,
  val hasRedCard: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class Scores365PositionDto(
  val id: Int? = null,
  val name: String? = null,
  val shortName: String? = null,
)

@JsonClass(generateAdapter = true)
data class Scores365YardFormationDto(
  val line: Int? = null,
  val fieldPosition: Int? = null,
  val fieldLine: Int? = null,
  val fieldSide: Int? = null,
)

@JsonClass(generateAdapter = true)
data class Scores365AbsenceDetailDto(
  val categoryId: Int? = null,
  val reason: String? = null,
  val expectedReturn: String? = null,
  val imageId: String? = null,
)

interface Scores365Api {
  @GET("web/games/allscores/?appTypeId=5&langId=27&timezoneName=Asia/Riyadh&sports=1")
  suspend fun getGamesForDate(
    @Query("startDate") startDate: String,
    @Query("endDate") endDate: String,
  ): Scores365AllScoresResponse

  @GET("web/game/?appTypeId=5&langId=27&timezoneName=Asia/Riyadh")
  suspend fun getGameDetails(
    @Query("gameId") gameId: Long,
  ): Scores365GameDetailResponse

  @GET("web/competitions/?appTypeId=5&langId=27&timezoneName=Asia/Riyadh&sports=1")
  suspend fun getCompetitions(): Scores365CompetitionsResponse = Scores365CompetitionsResponse()
}
