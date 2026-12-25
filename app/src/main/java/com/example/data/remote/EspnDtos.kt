package com.example.data.remote

import com.squareup.moshi.JsonClass
import com.squareup.moshi.JsonQualifier

// Kotlin annotations default to RUNTIME retention at bytecode/runtime level;
// omitting explicit @Retention avoids Moshi 1.15.2 + KSP2 enum-proxy crash in MoshiApiUtilKt.generator.
@Target(
  AnnotationTarget.FUNCTION,
  AnnotationTarget.PROPERTY,
  AnnotationTarget.VALUE_PARAMETER,
  AnnotationTarget.FIELD,
)
@JsonQualifier
annotation class FlexibleCalendar

@Target(
  AnnotationTarget.FUNCTION,
  AnnotationTarget.PROPERTY,
  AnnotationTarget.VALUE_PARAMETER,
  AnnotationTarget.FIELD,
)
@JsonQualifier
annotation class FlexibleInt

@Target(
  AnnotationTarget.FUNCTION,
  AnnotationTarget.PROPERTY,
  AnnotationTarget.VALUE_PARAMETER,
  AnnotationTarget.FIELD,
)
@JsonQualifier
annotation class FlexibleBool

@JsonClass(generateAdapter = true)
data class EspnScoreboardResponse(
  val leagues: List<EspnLeagueDto>? = null,
  val events: List<EspnEventDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnLinkDto(
  val href: String? = null,
  val rel: List<String>? = null,
  val text: String? = null,
  val shortText: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnLeagueDto(
  val id: String? = null,
  val name: String? = null,
  val shortName: String? = null,
  val midsizeName: String? = null,
  val abbreviation: String? = null,
  val slug: String? = null,
  val logos: List<EspnLogoDto>? = null,
  val season: EspnLeagueSeasonDto? = null,
  val calendarStartDate: String? = null,
  val calendarEndDate: String? = null,
  @FlexibleCalendar val calendar: List<String>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnLeagueSeasonDto(
  val year: Int? = null,
  val startDate: String? = null,
  val endDate: String? = null,
  val displayName: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnLogoDto(
  val href: String? = null,
  val rel: List<String>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnEventDto(
  val id: String? = null,
  val uid: String? = null,
  val date: String? = null,
  val name: String? = null,
  val shortName: String? = null,
  val season: EspnSeasonDto? = null,
  val league: EspnLeagueDto? = null,
  val links: List<EspnLinkDto>? = null,
  val competitions: List<EspnCompetitionDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnSeasonDto(
  val slug: String? = null,
  val displayName: String? = null,
  val name: String? = null,
  val abbreviation: String? = null,
  val type: Int? = null,
)

@JsonClass(generateAdapter = true)
data class EspnCompetitionDto(
  val id: String? = null,
  val uid: String? = null,
  val date: String? = null,
  @FlexibleInt val attendance: Int? = null,
  val league: EspnLeagueDto? = null,
  val venue: EspnVenueDto? = null,
  val competitors: List<EspnCompetitorDto>? = null,
  val details: List<EspnDetailDto>? = null,
  val status: EspnStatusDto? = null,
  val notes: List<EspnNoteDto>? = null,
  val broadcasts: List<EspnBroadcastDto>? = null,
  val officials: List<EspnOfficialDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnNoteDto(
  val type: String? = null,
  val text: String? = null,
  val headline: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnWeekDto(
  val number: Int? = null,
  val text: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnSeasonHeaderDto(
  val year: Int? = null,
  val name: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnOfficialDto(
  val fullName: String? = null,
  val displayName: String? = null,
  val position: EspnOfficialPositionDto? = null,
)

@JsonClass(generateAdapter = true)
data class EspnOfficialPositionDto(
  val name: String? = null,
  val displayName: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnBroadcastDto(
  val media: EspnBroadcastMediaDto? = null,
)

@JsonClass(generateAdapter = true)
data class EspnBroadcastMediaDto(
  val shortName: String? = null,
  val name: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnVenueDto(
  val fullName: String? = null,
  val address: EspnAddressDto? = null,
)

@JsonClass(generateAdapter = true)
data class EspnAddressDto(
  val city: String? = null,
  val country: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnCompetitorDto(
  val id: String? = null,
  val homeAway: String? = null,
  val winner: Boolean? = null,
  val score: String? = null,
  val form: String? = null,
  val team: EspnTeamDto? = null,
  val records: List<EspnRecordDto>? = null,
  val record: List<EspnRecordDto>? = null,
  val statistics: List<EspnStatDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnTeamDto(
  val id: String? = null,
  val name: String? = null,
  val shortDisplayName: String? = null,
  val displayName: String? = null,
  val abbreviation: String? = null,
  val logo: String? = null,
  val logos: List<EspnLogoDto>? = null,
  val color: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnRecordDto(
  val type: String? = null,
  val summary: String? = null,
  val displayValue: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnStatDto(
  val name: String? = null,
  val displayValue: String? = null,
  val label: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnDetailDto(
  val type: EspnDetailTypeDto? = null,
  val clock: EspnClockDto? = null,
  val period: EspnPeriodDto? = null,
  val team: EspnTeamRefDto? = null,
  val scoringPlay: Boolean? = null,
  val penaltyKick: Boolean? = null,
  val ownGoal: Boolean? = null,
  val redCard: Boolean? = null,
  val yellowCard: Boolean? = null,
  val athletesInvolved: List<EspnAthleteDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnPeriodDto(
  val number: Int? = null,
)

@JsonClass(generateAdapter = true)
data class EspnDetailTypeDto(
  val id: String? = null,
  val text: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnClockDto(
  val displayValue: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnTeamRefDto(
  val id: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnAthleteDto(
  val id: String? = null,
  val displayName: String? = null,
  val shortName: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnStatusDto(
  val clock: Double? = null,
  val displayClock: String? = null,
  val period: Int? = null,
  val type: EspnStatusTypeDto? = null,
)

@JsonClass(generateAdapter = true)
data class EspnStatusTypeDto(
  val id: String? = null,
  val name: String? = null,
  val state: String? = null,
  val completed: Boolean? = null,
  val description: String? = null,
  val detail: String? = null,
  val shortDetail: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnMatchSummaryResponse(
  val boxscore: EspnBoxscoreDto? = null,
  val gameInfo: EspnGameInfoDto? = null,
  val header: EspnSummaryHeaderDto? = null,
  val keyEvents: List<EspnKeyEventDto>? = null,
  val rosters: List<EspnRosterDto>? = null,
  val lastFiveGames: List<EspnTeamLastFiveDto>? = null,
  val broadcasts: List<EspnBroadcastDto>? = null,
  val injuries: List<EspnTeamInjuriesDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnSummaryHeaderDto(
  val id: String? = null,
  val league: EspnLeagueDto? = null,
  val week: EspnWeekDto? = null,
  val season: EspnSeasonHeaderDto? = null,
  val competitions: List<EspnCompetitionDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnBoxscoreDto(
  val teams: List<EspnBoxscoreTeamDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnBoxscoreTeamDto(
  val team: EspnTeamDto? = null,
  val statistics: List<EspnStatDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnGameInfoDto(
  val venue: EspnVenueDto? = null,
  @FlexibleInt val attendance: Int? = null,
  val officials: List<EspnOfficialDto>? = null,
  val commentator: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnTeamLastFiveDto(
  val team: EspnTeamDto? = null,
  val events: List<EspnPastGameDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnPastGameDto(
  val id: String? = null,
  val gameDate: String? = null,
  val score: String? = null,
  val atVs: String? = null,
  val gameResult: String? = null,
  val roundName: String? = null,
  val leagueAbbreviation: String? = null,
  val opponent: EspnTeamDto? = null,
  val opponentLogo: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnKeyEventDto(
  val id: String? = null,
  val clock: EspnClockDto? = null,
  val period: EspnPeriodDto? = null,
  val text: String? = null,
  val shortText: String? = null,
  val type: EspnDetailTypeDto? = null,
  val team: EspnTeamRefDto? = null,
  val scoringPlay: Boolean? = null,
  val participants: List<EspnParticipantDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnParticipantDto(
  val athlete: EspnAthleteDto? = null,
)

@JsonClass(generateAdapter = true)
data class EspnRosterDto(
  val homeAway: String? = null,
  val formation: String? = null,
  val team: EspnTeamDto? = null,
  val roster: List<EspnRosterEntryDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnRosterEntryDto(
  @FlexibleBool val active: Boolean? = null,
  @FlexibleBool val starter: Boolean? = null,
  @FlexibleBool val didNotPlay: Boolean? = null,
  val reason: String? = null,
  val jersey: String? = null,
  val formationPlace: String? = null,
  @FlexibleBool val subbedIn: Boolean? = null,
  @FlexibleBool val subbedOut: Boolean? = null,
  val position: EspnPositionDto? = null,
  val athlete: EspnAthleteDto? = null,
  val plays: List<EspnRosterPlayDto>? = null,
  val stats: List<EspnPlayerStatDto>? = null,
  val injuries: List<EspnInjuryItemDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnRosterPlayDto(
  val clock: EspnClockDto? = null,
  val redCard: Boolean? = null,
  val yellowCard: Boolean? = null,
  val scoringPlay: Boolean? = null,
  val substitution: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class EspnPlayerStatDto(
  val name: String? = null,
  val value: Double? = null,
  val displayValue: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnTeamInjuriesDto(
  val team: EspnTeamDto? = null,
  val injuries: List<EspnInjuryItemDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnInjuryItemDto(
  val status: String? = null,
  val shortComment: String? = null,
  val longComment: String? = null,
  val type: EspnInjuryTypeDto? = null,
  val details: EspnInjuryDetailsDto? = null,
  val athlete: EspnInjuryAthleteDto? = null,
)

@JsonClass(generateAdapter = true)
data class EspnInjuryTypeDto(
  val name: String? = null,
  val description: String? = null,
  val abbreviation: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnInjuryDetailsDto(
  val type: String? = null,
  val detail: String? = null,
  val side: String? = null,
  val returnDate: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnInjuryAthleteDto(
  val id: String? = null,
  val displayName: String? = null,
  val shortName: String? = null,
  val jersey: String? = null,
  val position: EspnPositionDto? = null,
)

@JsonClass(generateAdapter = true)
data class EspnPositionDto(
  val id: String? = null,
  val name: String? = null,
  val abbreviation: String? = null,
  val displayName: String? = null,
)

data class EspnScheduleScoreDto(
  val intScore: Int? = null,
)

@JsonClass(generateAdapter = true)
data class EspnTeamScheduleResponse(
  val season: EspnSeasonDto? = null,
  val team: EspnTeamScheduleHeaderDto? = null,
  val events: List<EspnTeamScheduleEventDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnTeamScheduleHeaderDto(
  val id: String? = null,
  val abbreviation: String? = null,
  val location: String? = null,
  val name: String? = null,
  val displayName: String? = null,
  val logo: String? = null,
  val logos: List<EspnLogoDto>? = null,
  val recordSummary: String? = null,
  val seasonSummary: String? = null,
  val standingSummary: String? = null,
)

@JsonClass(generateAdapter = true)
data class EspnTeamScheduleEventDto(
  val id: String? = null,
  val uid: String? = null,
  val date: String? = null,
  val name: String? = null,
  val shortName: String? = null,
  val season: EspnSeasonDto? = null,
  val league: EspnLeagueDto? = null,
  val links: List<EspnLinkDto>? = null,
  val competitions: List<EspnTeamScheduleCompetitionDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnTeamScheduleCompetitionDto(
  val id: String? = null,
  val uid: String? = null,
  val date: String? = null,
  @FlexibleInt val attendance: Int? = null,
  val league: EspnLeagueDto? = null,
  val venue: EspnVenueDto? = null,
  val competitors: List<EspnTeamScheduleCompetitorDto>? = null,
  val status: EspnStatusDto? = null,
  val notes: List<EspnNoteDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnTeamScheduleCompetitorDto(
  val id: String? = null,
  val homeAway: String? = null,
  val winner: Boolean? = null,
  val score: EspnScheduleScoreDto? = null,
  val team: EspnTeamDto? = null,
  val records: List<EspnRecordDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnStandingsResponse(
  val id: String? = null,
  val name: String? = null,
  val abbreviation: String? = null,
  val standings: EspnStandingsTableDto? = null,
  val children: List<EspnStandingsChildDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnStandingsChildDto(
  val id: String? = null,
  val name: String? = null,
  val abbreviation: String? = null,
  val standings: EspnStandingsTableDto? = null,
)

@JsonClass(generateAdapter = true)
data class EspnStandingsTableDto(
  val id: String? = null,
  val name: String? = null,
  val displayName: String? = null,
  @FlexibleInt val season: Int? = null,
  val seasonDisplayName: String? = null,
  val entries: List<EspnStandingsEntryDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnStandingsEntryDto(
  val team: EspnTeamDto? = null,
  val note: EspnStandingsNoteDto? = null,
  val stats: List<EspnStandingsStatDto>? = null,
)

@JsonClass(generateAdapter = true)
data class EspnStandingsNoteDto(
  val color: String? = null,
  val description: String? = null,
  @FlexibleInt val rank: Int? = null,
)

@JsonClass(generateAdapter = true)
data class EspnStandingsStatDto(
  val name: String? = null,
  val abbreviation: String? = null,
  val displayName: String? = null,
  val shortDisplayName: String? = null,
  val type: String? = null,
  val value: Double? = null,
  val displayValue: String? = null,
)
