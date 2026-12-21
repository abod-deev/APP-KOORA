package com.example.domain.model

/**
 * Formats an Arabic plain-text share summary for a match so users can share
 * scores, kickoff times, competition, and stadium metadata natively via Android's share sheet.
 */
object MatchShareFormatter {

  fun formatMatchSummary(data: MatchDetailData): String {
    return formatMatchSummary(
      match = data.match,
      roundLabel = data.roundLabel,
    )
  }

  fun formatMatchSummary(
    match: MatchItem,
    roundLabel: String? = null,
  ): String {
    val header = buildString {
      append(match.leagueArabicName)
      roundLabel?.takeIf { it.isNotBlank() }?.let { round ->
        append(" • ")
        append(round)
      }
    }

    val matchupLine = when (match.status) {
      MatchStatus.LIVE,
      MatchStatus.FINISHED -> {
        val homeScore = match.homeTeam.score ?: 0
        val awayScore = match.awayTeam.score ?: 0
        "${match.homeTeam.arabicName} $homeScore - $awayScore ${match.awayTeam.arabicName} (${match.minuteDisplay})"
      }

      MatchStatus.UPCOMING -> {
        "${match.homeTeam.arabicName} × ${match.awayTeam.arabicName} • ${match.kickoffTimeFormatted} (بتوقيت مكة)"
      }

      MatchStatus.POSTPONED -> {
        "${match.homeTeam.arabicName} × ${match.awayTeam.arabicName} (مؤجلة)"
      }
    }

    val stadiumLine = listOfNotNull(
      match.venueName?.takeIf { it.isNotBlank() },
      match.venueCity?.takeIf { it.isNotBlank() },
    ).distinct().joinToString("، ")

    return buildList {
      add(header)
      add(matchupLine)
      if (stadiumLine.isNotBlank()) {
        add("الملعب: $stadiumLine")
      }
      add("عبر تطبيق ملاعب")
    }.joinToString("\n")
  }
}
