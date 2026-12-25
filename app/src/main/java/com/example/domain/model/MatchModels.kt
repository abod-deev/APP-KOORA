package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class MatchStatus {
  LIVE,
  UPCOMING,
  FINISHED,
  POSTPONED,
  CANCELED,
  ABANDONED,
  SUSPENDED,
  UNKNOWN,
}

enum class MatchFilter {
  ALL,
  LIVE,
  UPCOMING,
  FINISHED,
}

@Serializable
enum class MatchEventType {
  GOAL,
  PENALTY_GOAL,
  MISSED_PENALTY,
  OWN_GOAL,
  YELLOW_CARD,
  RED_CARD,
  SUBSTITUTION,
}

fun MatchEventType.isHighlightEvent(): Boolean = when (this) {
  MatchEventType.GOAL,
  MatchEventType.PENALTY_GOAL,
  MatchEventType.MISSED_PENALTY,
  MatchEventType.OWN_GOAL,
  MatchEventType.RED_CARD -> true
  MatchEventType.YELLOW_CARD,
  MatchEventType.SUBSTITUTION -> false
}

data class PartitionedStats(
  val primary: List<MatchStatItem>,
  val extra: List<MatchStatItem>,
)

fun partitionMatchStats(stats: List<MatchStatItem>): PartitionedStats {
  if (stats.size <= 5) {
    return PartitionedStats(primary = stats, extra = emptyList())
  }
  val primaryKeys = setOf(
    "possessionPct",
    "possession",
    "totalShots",
    "shotsOnTarget",
    "wonCorners",
    "cornerKicks",
    "foulsCommitted",
    "points",
    "totalGoals",
    "goalsConceded",
    "goalDifference",
  )
  val matchedPrimary = stats.filter { it.key in primaryKeys }
  val primary = if (matchedPrimary.size in 3..6) {
    matchedPrimary
  } else {
    stats.take(5)
  }
  val primarySet = primary.toHashSet()
  val extra = stats.filterNot { it in primarySet }
  return PartitionedStats(primary = primary, extra = extra)
}

@Serializable
data class TeamInfo(
  val id: String,
  val name: String,
  val arabicName: String,
  val abbreviation: String,
  val logoUrl: String?,
  val score: Int?,
  val isWinner: Boolean,
  val record: String?,
)

@Serializable
data class MatchEvent(
  val id: String,
  val clock: String,
  val type: MatchEventType,
  val playerName: String,
  val secondaryPlayerName: String? = null,
  val isHomeTeam: Boolean,
  val period: Int = 0,
)

@Serializable
enum class ThemePreference {
  SYSTEM,
  DARK,
  LIGHT,
}

@Serializable
data class MatchStatItem(
  val label: String,
  val homeValue: String,
  val awayValue: String,
  val homeRatio: Float,
  val key: String = "",
)

@Serializable
data class MatchLineupPlayer(
  val name: String,
  val jersey: String,
  val position: String,
  val isStarter: Boolean,
  val formationPlace: Int = 0,
  val positionName: String = "",
  val subbedIn: Boolean = false,
  val subbedOut: Boolean = false,
)

@Serializable
enum class AbsenceReasonType {
  INJURY,
  RED_CARD,
  SUSPENSION,
  OTHER,
}

@Serializable
data class AbsentPlayer(
  val name: String,
  val jersey: String = "-",
  val position: String = "",
  val reasonType: AbsenceReasonType,
  val reasonLabel: String,
)

@Serializable
data class MatchItem(
  val id: String,
  val leagueSlug: String,
  val leagueName: String,
  val leagueArabicName: String,
  val leagueLogoUrl: String?,
  val dateIso: String,
  val epochMillis: Long,
  val kickoffTimeFormatted: String,
  val status: MatchStatus,
  val statusCode: String,
  val minuteDisplay: String,
  val venueName: String?,
  val venueCity: String?,
  val homeTeam: TeamInfo,
  val awayTeam: TeamInfo,
  val keyEvents: List<MatchEvent> = emptyList(),
  val liveClockSeconds: Int? = null,
  val clockFetchedAtMs: Long = 0L,
  val fetchedAtMs: Long = 0L,
)

data class LeagueGroup(
  val leagueSlug: String,
  val leagueName: String,
  val leagueArabicName: String,
  val leagueLogoUrl: String?,
  val priority: Int,
  val matches: List<MatchItem>,
)

@Serializable
data class LeagueSeasonSchedule(
  val leagueSlug: String,
  val leagueArabicName: String,
  val leagueLogoUrl: String?,
  val seasonDisplayName: String?,
  val matches: List<MatchItem>,
)

@Serializable
data class TeamCompetitionOption(
  val slug: String,
  val arabicName: String,
  val logoUrl: String?,
  val matchCount: Int,
)

@Serializable
data class TeamSeasonSchedule(
  val teamId: String,
  val teamName: String,
  val teamArabicName: String,
  val teamLogoUrl: String?,
  val seasonDisplayName: String?,
  val recordSummary: String? = null,
  val standingSummary: String? = null,
  val competitions: List<TeamCompetitionOption>,
  val matches: List<MatchItem>,
)

@Serializable
data class FavoriteTeamInfo(
  val id: String,
  val arabicName: String,
  val logoUrl: String? = null,
)

data class TeamSeasonSummary(
  val played: Int,
  val wins: Int,
  val draws: Int,
  val losses: Int,
  val goalsFor: Int,
  val goalsAgainst: Int,
)

@Serializable
data class LeagueStandingEntry(
  val rank: Int,
  val teamId: String,
  val teamName: String,
  val teamArabicName: String,
  val teamLogoUrl: String?,
  val played: Int,
  val won: Int,
  val drawn: Int,
  val lost: Int,
  val goalsFor: Int,
  val goalsAgainst: Int,
  val goalDifference: Int,
  val points: Int,
  val zoneLabel: String? = null,
  val zoneColorHex: String? = null,
)

@Serializable
data class LeagueStandingGroup(
  val groupName: String?,
  val entries: List<LeagueStandingEntry>,
)

@Serializable
data class LeagueStandingsData(
  val leagueSlug: String,
  val leagueArabicName: String,
  val leagueLogoUrl: String?,
  val seasonDisplayName: String?,
  val groups: List<LeagueStandingGroup>,
)

data class MatchStatusCounts(
  val all: Int = 0,
  val live: Int = 0,
  val upcoming: Int = 0,
  val finished: Int = 0,
)

@Serializable
data class RecentMatchResult(
  val id: String,
  val opponentArabicName: String,
  val opponentLogoUrl: String?,
  val opponentId: String?,
  val score: String,
  val resultCode: String, // "W", "D", "L"
  val isHomeGame: Boolean,
  val dateLabel: String,
)

@Serializable
enum class LineupStatus {
  NONE,
  PROBABLE,
  OFFICIAL,
}

@Serializable
data class MatchDetailData(
  val match: MatchItem,
  val stats: List<MatchStatItem>,
  val events: List<MatchEvent>,
  val homeLineup: List<MatchLineupPlayer>,
  val awayLineup: List<MatchLineupPlayer>,
  val formationHome: String?,
  val formationAway: String?,
  val attendance: String?,
  val roundLabel: String? = null,
  val refereeName: String? = null,
  val commentatorName: String? = null,
  val broadcasters: List<String> = emptyList(),
  val homeFormString: String? = null,
  val awayFormString: String? = null,
  val homeRecentGames: List<RecentMatchResult> = emptyList(),
  val awayRecentGames: List<RecentMatchResult> = emptyList(),
  val homeAbsent: List<AbsentPlayer> = emptyList(),
  val awayAbsent: List<AbsentPlayer> = emptyList(),
  val lineupStatus: LineupStatus = LineupStatus.NONE,
)

data class HalfTimeSummary(
  val showDivider: Boolean,
  val secondHalfEvents: List<MatchEvent>,
  val firstHalfEvents: List<MatchEvent>,
  val homeFirstHalfGoals: Int,
  val awayFirstHalfGoals: Int,
)

fun computeHalfTimeSummary(
  events: List<MatchEvent>,
  status: MatchStatus,
  minuteDisplay: String,
): HalfTimeSummary {
  val firstHalf = mutableListOf<MatchEvent>()
  val secondHalf = mutableListOf<MatchEvent>()

  events.forEach { event ->
    val isFirstHalf = when {
      event.period == 1 -> true
      event.period >= 2 -> false
      else -> {
        val baseMinute = Regex("(\\d+)").find(event.clock)?.groupValues?.getOrNull(1)?.toIntOrNull()
        baseMinute != null && baseMinute <= 45
      }
    }
    if (isFirstHalf) {
      firstHalf += event
    } else {
      secondHalf += event
    }
  }

  val liveMinute = Regex("(\\d+)").find(minuteDisplay)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
  val reachedHalfTime = status == MatchStatus.FINISHED ||
    (status == MatchStatus.LIVE && (
      secondHalf.isNotEmpty() ||
        minuteDisplay.contains("استراحة") ||
        liveMinute > 45
      ))

  val isGoal: (MatchEventType) -> Boolean = {
    it == MatchEventType.GOAL ||
      it == MatchEventType.PENALTY_GOAL ||
      it == MatchEventType.OWN_GOAL
  }

  return HalfTimeSummary(
    showDivider = reachedHalfTime,
    secondHalfEvents = secondHalf,
    firstHalfEvents = firstHalf,
    homeFirstHalfGoals = firstHalf.count { isGoal(it.type) && it.isHomeTeam },
    awayFirstHalfGoals = firstHalf.count { isGoal(it.type) && !it.isHomeTeam },
  )
}

private val LIVE_STOPPAGE_CLOCK_REGEX = Regex("""^(\d+)'?\s*\+\s*(\d+)'?$""")
private val LIVE_REGULAR_CLOCK_REGEX = Regex("""^(\d+)(?::(\d{1,2}))?'?$""")

fun isRunningLiveClock(minuteDisplay: String): Boolean {
  val trimmed = minuteDisplay.trim()
  if (trimmed.isEmpty()) return false
  return LIVE_STOPPAGE_CLOCK_REGEX.matches(trimmed) || LIVE_REGULAR_CLOCK_REGEX.matches(trimmed)
}

fun formatLiveClockWithSeconds(
  match: MatchItem,
  nowMs: Long,
): String {
  if (match.status != MatchStatus.LIVE) return match.minuteDisplay
  val trimmed = match.minuteDisplay.trim()
  if (!isRunningLiveClock(trimmed)) return match.minuteDisplay

  val elapsedSec = if (match.clockFetchedAtMs > 0L) {
    ((nowMs - match.clockFetchedAtMs) / 1000L).toInt().coerceAtLeast(0)
  } else {
    0
  }

  LIVE_STOPPAGE_CLOCK_REGEX.matchEntire(trimmed)?.let { m ->
    val baseMin = m.groupValues[1].toIntOrNull() ?: return match.minuteDisplay
    val addedMin = m.groupValues[2].toIntOrNull() ?: return match.minuteDisplay
    val totalAddedSec = addedMin * 60 + elapsedSec
    val dispAddedMin = totalAddedSec / 60
    val dispSec = totalAddedSec % 60
    return "$baseMin+$dispAddedMin:${dispSec.toString().padStart(2, '0')}"
  }

  LIVE_REGULAR_CLOCK_REGEX.matchEntire(trimmed)?.let { m ->
    val parsedMin = m.groupValues[1].toIntOrNull() ?: return match.minuteDisplay
    val parsedSec = m.groupValues[2].toIntOrNull()
    val seedTotalSec = when {
      parsedSec != null -> parsedMin * 60 + parsedSec.coerceIn(0, 59)
      match.liveClockSeconds != null && match.liveClockSeconds >= 0 &&
        (match.liveClockSeconds / 60) == parsedMin -> match.liveClockSeconds
      else -> parsedMin * 60
    }
    val totalSec = seedTotalSec + elapsedSec
    val dispMin = totalSec / 60
    val dispSec = totalSec % 60
    return "${dispMin.toString().padStart(2, '0')}:${dispSec.toString().padStart(2, '0')}"
  }

  return match.minuteDisplay
}
