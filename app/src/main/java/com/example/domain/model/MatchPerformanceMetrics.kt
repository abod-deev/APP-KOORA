package com.example.domain.model

import kotlin.math.roundToInt

data class MatchPerformanceMetrics(
  val homePossessionPct: Float,
  val awayPossessionPct: Float,
  val homeShotsTotal: Int,
  val awayShotsTotal: Int,
  val homeShotsOnTarget: Int,
  val awayShotsOnTarget: Int,
  val homeShotAccuracyPct: Int,
  val awayShotAccuracyPct: Int,
  val homeDominanceShare: Float,
  val homeRating: Float,
  val awayRating: Float,
) {
  companion object {
    fun fromDetail(data: MatchDetailData): MatchPerformanceMetrics? {
      if (data.stats.isEmpty()) return null

      val homePoss = extractStatNumber(
        stats = data.stats,
        keys = setOf("possessionPct"),
        labelFragments = listOf("استحواذ", "possession"),
        isHome = true,
      )
      val awayPoss = extractStatNumber(
        stats = data.stats,
        keys = setOf("possessionPct"),
        labelFragments = listOf("استحواذ", "possession"),
        isHome = false,
      )
      val totalPoss = (homePoss ?: 50f) + (awayPoss ?: 50f)
      val normalizedHomePoss = if (totalPoss > 0f) {
        ((homePoss ?: 50f) / totalPoss * 100f).coerceIn(10f, 90f)
      } else {
        50f
      }
      val normalizedAwayPoss = 100f - normalizedHomePoss

      val homeShots = extractStatNumber(
        stats = data.stats,
        keys = setOf("totalShots"),
        labelFragments = listOf("إجمالي التسديدات", "total shots"),
        isHome = true,
      )?.roundToInt() ?: 0
      val awayShots = extractStatNumber(
        stats = data.stats,
        keys = setOf("totalShots"),
        labelFragments = listOf("إجمالي التسديدات", "total shots"),
        isHome = false,
      )?.roundToInt() ?: 0

      val homeOnTarget = extractStatNumber(
        stats = data.stats,
        keys = setOf("shotsOnTarget"),
        labelFragments = listOf("على المرمى", "on target"),
        isHome = true,
      )?.roundToInt() ?: 0
      val awayOnTarget = extractStatNumber(
        stats = data.stats,
        keys = setOf("shotsOnTarget"),
        labelFragments = listOf("على المرمى", "on target"),
        isHome = false,
      )?.roundToInt() ?: 0

      val homeAccuracy = if (homeShots > 0) ((homeOnTarget * 100f) / homeShots).roundToInt().coerceIn(0, 100) else 0
      val awayAccuracy = if (awayShots > 0) ((awayOnTarget * 100f) / awayShots).roundToInt().coerceIn(0, 100) else 0

      val homeCorners = extractStatNumber(
        stats = data.stats,
        keys = setOf("wonCorners"),
        labelFragments = listOf("الركنيات", "corner"),
        isHome = true,
      ) ?: 0f
      val awayCorners = extractStatNumber(
        stats = data.stats,
        keys = setOf("wonCorners"),
        labelFragments = listOf("الركنيات", "corner"),
        isHome = false,
      ) ?: 0f

      val homeGoals = (data.match.homeTeam.score ?: 0).toFloat()
      val awayGoals = (data.match.awayTeam.score ?: 0).toFloat()

      val homeAttackRaw = (normalizedHomePoss * 0.35f) +
        (homeShots * 1.4f) +
        (homeOnTarget * 3.2f) +
        (homeCorners * 1.1f) +
        (homeGoals * 6f)
      val awayAttackRaw = (normalizedAwayPoss * 0.35f) +
        (awayShots * 1.4f) +
        (awayOnTarget * 3.2f) +
        (awayCorners * 1.1f) +
        (awayGoals * 6f)

      val totalAttack = homeAttackRaw + awayAttackRaw
      val dominanceShare = if (totalAttack > 0f) {
        (homeAttackRaw / totalAttack).coerceIn(0.15f, 0.85f)
      } else {
        0.5f
      }

      val homeRating = computeRating(
        possession = normalizedHomePoss,
        shotsOnTarget = homeOnTarget,
        goals = homeGoals.roundToInt(),
        conceded = awayGoals.roundToInt(),
      )
      val awayRating = computeRating(
        possession = normalizedAwayPoss,
        shotsOnTarget = awayOnTarget,
        goals = awayGoals.roundToInt(),
        conceded = homeGoals.roundToInt(),
      )

      return MatchPerformanceMetrics(
        homePossessionPct = normalizedHomePoss,
        awayPossessionPct = normalizedAwayPoss,
        homeShotsTotal = homeShots,
        awayShotsTotal = awayShots,
        homeShotsOnTarget = homeOnTarget,
        awayShotsOnTarget = awayOnTarget,
        homeShotAccuracyPct = homeAccuracy,
        awayShotAccuracyPct = awayAccuracy,
        homeDominanceShare = dominanceShare,
        homeRating = homeRating,
        awayRating = awayRating,
      )
    }

    private fun computeRating(
      possession: Float,
      shotsOnTarget: Int,
      goals: Int,
      conceded: Int,
    ): Float {
      val base = 5.8f +
        ((possession - 50f) * 0.02f) +
        (shotsOnTarget.coerceAtMost(8) * 0.16f) +
        (goals.coerceAtMost(4) * 0.42f) -
        (conceded.coerceAtMost(4) * 0.15f)
      val clamped = base.coerceIn(5.0f, 9.8f)
      return (clamped * 10f).roundToInt() / 10f
    }

    private fun extractStatNumber(
      stats: List<MatchStatItem>,
      keys: Set<String>,
      labelFragments: List<String>,
      isHome: Boolean,
    ): Float? {
      val matched = stats.firstOrNull { item ->
        (item.key.isNotBlank() && item.key in keys) ||
          labelFragments.any { frag -> item.label.contains(frag, ignoreCase = true) }
      } ?: return null

      val rawValue = if (isHome) matched.homeValue else matched.awayValue
      return rawValue.replace("%", "").trim().toFloatOrNull()
    }
  }
}
