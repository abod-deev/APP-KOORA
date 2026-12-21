package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.MatchLineupPlayer
import com.example.domain.model.MatchStatItem
import com.example.domain.model.partitionMatchStats
import com.example.ui.theme.LocalMalaebColors
import com.example.ui.theme.MalaebRadius
import com.example.ui.theme.MalaebSpacing
import com.example.ui.theme.tabularNumeric

private val COMPOUND_SURNAME_PARTICLES = setOf(
  "فان",
  "دي",
  "دا",
  "دو",
  "دوس",
  "داس",
  "دل",
  "بن",
  "ابن",
  "آيت",
  "آل",
  "عبد",
  "أبو",
  "أو",
  "سانت",
  "سان",
  "لا",
  "لو",
  "ماك",
  "ألكسندر",
  "van",
  "de",
  "da",
  "dos",
  "del",
  "di",
  "ben",
  "al",
  "el",
  "saint",
  "san",
  "la",
  "le",
  "mac",
  "mc",
)

private val INITIAL_PREFIX_REGEX = Regex("^[\\p{L}]\\.\\s*")

internal fun formatPitchPlayerName(rawName: String): String {
  val cleaned = rawName.trim().replace(INITIAL_PREFIX_REGEX, "")
  if (cleaned.isBlank()) return rawName.trim()

  val tokens = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
  if (tokens.size <= 1) return cleaned
  if (tokens.size == 2 && cleaned.length <= 13) return cleaned

  val last = tokens.last()
  val prev = tokens[tokens.lastIndex - 1]
  if (prev.lowercase() in COMPOUND_SURNAME_PARTICLES || prev.startsWith("عبد")) {
    return "$prev $last"
  }
  return last
}

@Composable
fun AnimatedStatComparisonCard(
  stats: List<MatchStatItem>,
  homeName: String,
  awayName: String,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  val partitioned = remember(stats) { partitionMatchStats(stats) }
  var showAllStats by remember(homeName, awayName) { mutableStateOf(false) }
  var triggered by remember { mutableStateOf(false) }
  LaunchedEffect(stats) { triggered = true }

  val displayedStats = remember(partitioned, showAllStats) {
    if (showAllStats) partitioned.primary + partitioned.extra else partitioned.primary
  }
  val arrowRotation by animateFloatAsState(
    targetValue = if (showAllStats) 180f else 0f,
    animationSpec = tween(durationMillis = 200),
    label = "stats_expand_arrow_rotation",
  )

  Surface(
    shape = RoundedCornerShape(MalaebRadius.lg),
    color = tokens.surface,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(MalaebSpacing.md),
      modifier = Modifier
        .fillMaxWidth()
        .animateContentSize(animationSpec = tween(durationMillis = 220))
        .padding(MalaebSpacing.md),
    ) {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = homeName,
          style = MaterialTheme.typography.labelLarge,
          color = tokens.brandAccent,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(MalaebSpacing.sm))
        Text(
          text = awayName,
          style = MaterialTheme.typography.labelLarge,
          color = tokens.awayAccent,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.End,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
      }

      displayedStats.forEach { stat ->
        val animatedRatio by animateFloatAsState(
          targetValue = if (triggered) stat.homeRatio.coerceIn(0.05f, 0.95f) else 0.5f,
          animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
          label = "stat_${stat.key}_${stat.label}",
        )
        val homeLeads = stat.homeRatio > 0.501f
        val awayLeads = stat.homeRatio < 0.499f

        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = stat.homeValue,
              style = MaterialTheme.typography.labelLarge.tabularNumeric().copy(
                fontWeight = FontWeight.Bold,
              ),
              color = if (homeLeads) tokens.brandAccent else tokens.textPrimary,
            )
            Text(
              text = stat.label,
              style = MaterialTheme.typography.bodySmall,
              color = tokens.textSecondary,
            )
            Text(
              text = stat.awayValue,
              style = MaterialTheme.typography.labelLarge.tabularNumeric().copy(
                fontWeight = FontWeight.Bold,
              ),
              color = if (awayLeads) tokens.awayAccent else tokens.textPrimary,
            )
          }
          Spacer(modifier = Modifier.height(4.dp))
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(5.dp)
              .clip(RoundedCornerShape(MalaebRadius.pill))
              .background(tokens.surfaceElevated),
          ) {
            Box(
              modifier = Modifier
                .weight(animatedRatio)
                .fillMaxHeight()
                .background(if (homeLeads) tokens.brandAccent else tokens.brandAccent.copy(alpha = 0.55f)),
            )
            Spacer(modifier = Modifier.width(2.dp))
            Box(
              modifier = Modifier
                .weight(1f - animatedRatio)
                .fillMaxHeight()
                .background(if (awayLeads) tokens.awayAccent else tokens.awayAccent.copy(alpha = 0.55f)),
            )
          }
        }
      }

      if (partitioned.extra.isNotEmpty()) {
        HorizontalDivider(thickness = 0.75.dp, color = tokens.divider)
        Row(
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(MalaebRadius.pill))
            .clickable(role = Role.Button) { showAllStats = !showAllStats }
            .padding(horizontal = MalaebSpacing.md, vertical = 10.dp)
            .testTag("stats_toggle_more_button"),
        ) {
          Text(
            text = stringResource(
              if (showAllStats) R.string.stats_show_less else R.string.stats_show_more,
            ),
            style = MaterialTheme.typography.labelLarge,
            color = tokens.brandAccent,
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.width(6.dp))
          Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = tokens.brandAccent,
            modifier = Modifier
              .size(20.dp)
              .rotate(arrowRotation),
          )
        }
      }
    }
  }
}

@Composable
fun SingleTeamPitchFormationView(
  formation: String?,
  starters: List<MatchLineupPlayer>,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  val pitchBg = if (tokens.isDark) Color(0xFF0A2B1B) else Color(0xFF145A38)
  val pitchStripe = if (tokens.isDark) Color(0xFF0E3723) else Color(0xFF1A6B43)
  val lineColor = Color.White.copy(alpha = 0.28f)

  // organizePlayersIntoLines returns [GK, DEF, MID, FWD]; reverse so FWD is at top & GK at bottom
  val tacticalLines = remember(starters, formation) {
    organizePlayersIntoLines(starters, formation, isAway = true)
  }

  Surface(
    shape = RoundedCornerShape(MalaebRadius.lg),
    color = pitchBg,
    modifier = modifier
      .fillMaxWidth()
      .testTag("single_team_pitch_view"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(332.dp),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val stripeCount = 7
        val stripeH = size.height / stripeCount
        for (i in 0 until stripeCount) {
          if (i % 2 == 1) {
            drawRect(
              color = pitchStripe,
              topLeft = Offset(0f, i * stripeH),
              size = Size(size.width, stripeH),
            )
          }
        }

        val stroke = 1.5.dp.toPx()
        val pad = 12.dp.toPx()
        val fieldW = size.width - pad * 2
        val fieldH = size.height - pad * 2

        // Outer half-pitch boundary
        drawRect(
          color = lineColor,
          topLeft = Offset(pad, pad),
          size = Size(fieldW, fieldH),
          style = Stroke(width = stroke),
        )
        // Top halfway arc
        val arcDiameter = fieldW * 0.30f
        drawArc(
          color = lineColor,
          startAngle = 0f,
          sweepAngle = 180f,
          useCenter = false,
          topLeft = Offset((size.width - arcDiameter) / 2f, pad - arcDiameter / 2f),
          size = Size(arcDiameter, arcDiameter),
          style = Stroke(width = stroke),
        )
        // Bottom penalty box (for GK)
        val boxW = fieldW * 0.56f
        val boxH = fieldH * 0.22f
        drawRect(
          color = lineColor,
          topLeft = Offset((size.width - boxW) / 2f, size.height - pad - boxH),
          size = Size(boxW, boxH),
          style = Stroke(width = stroke),
        )
        // Goal area inside penalty box
        val goalW = fieldW * 0.28f
        val goalH = fieldH * 0.09f
        drawRect(
          color = lineColor,
          topLeft = Offset((size.width - goalW) / 2f, size.height - pad - goalH),
          size = Size(goalW, goalH),
          style = Stroke(width = stroke),
        )
      }

      Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = MalaebSpacing.sm, vertical = MalaebSpacing.md),
      ) {
        if (!formation.isNullOrBlank()) {
          PitchFormationBadge(
            formation = formation,
            badgeColor = accentColor,
          )
        }

        Column(
          verticalArrangement = Arrangement.SpaceEvenly,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(top = MalaebSpacing.xs),
        ) {
          tacticalLines.forEach { line ->
            PitchPlayerRow(
              players = line,
              nodeColor = accentColor,
              textColor = Color.White,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PitchFormationBadge(
  formation: String,
  badgeColor: Color,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Surface(
      shape = RoundedCornerShape(MalaebRadius.pill),
      color = Color.Black.copy(alpha = 0.52f),
      border = BorderStroke(0.75.dp, badgeColor.copy(alpha = 0.8f)),
    ) {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
          text = formation,
          style = MaterialTheme.typography.labelMedium.tabularNumeric(),
          color = Color.White,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        )
      }
    }
  }
}

@Composable
private fun PitchPlayerRow(
  players: List<MatchLineupPlayer>,
  nodeColor: Color,
  textColor: Color,
) {
  // Always keep tactical rows Left -> Right (LB/LW on left, RB/RW on right) regardless of Arabic RTL
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Row(
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      players.forEach { player ->
        val displayName = remember(player.name) { formatPitchPlayerName(player.name) }
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier
            .weight(1f)
            .padding(horizontal = 2.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(27.dp)
              .clip(CircleShape)
              .background(nodeColor)
              .border(1.25.dp, Color.White, CircleShape),
          ) {
            Text(
              text = player.jersey,
              style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
              ),
              color = Color.White,
            )
          }
          Spacer(modifier = Modifier.height(3.dp))
          CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(MalaebRadius.xs))
                .background(Color.Black.copy(alpha = 0.42f))
                .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
              Text(
                text = displayName,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 10.sp,
                  lineHeight = 12.sp,
                ),
                color = textColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }
    }
  }
}

internal fun organizePlayersIntoLines(
  starters: List<MatchLineupPlayer>,
  formation: String?,
  isAway: Boolean,
): List<List<MatchLineupPlayer>> {
  if (starters.isEmpty()) return emptyList()

  val parsedCounts = formation
    ?.split("-")
    ?.mapNotNull { it.trim().toIntOrNull() }
    ?.takeIf { counts -> counts.isNotEmpty() && counts.sum() + 1 == starters.size }

  val backLineSize = parsedCounts?.firstOrNull() ?: 4

  val gk = starters.firstOrNull { isGoalkeeperPlayer(it) }
    ?: starters.firstOrNull { it.formationPlace == 1 }
    ?: starters.first()

  val outfield = starters.filter { it !== gk }

  val orderedOutfield = outfield
    .withIndex()
    .sortedWith(
      compareBy<IndexedValue<MatchLineupPlayer>>(
        { tacticalDepthScore(it.value, backLineSize) },
        { tacticalFormationPlaceTiebreak(it.value.formationPlace) },
        { it.index },
      ),
    )
    .map { it.value }

  val rawLines = mutableListOf<List<MatchLineupPlayer>>()
  rawLines.add(listOf(gk))

  if (parsedCounts != null) {
    var offset = 0
    parsedCounts.forEach { count ->
      val slice = orderedOutfield.subList(offset, (offset + count).coerceAtMost(orderedOutfield.size))
      if (slice.isNotEmpty()) {
        rawLines.add(sortLineLeftToRight(slice))
      }
      offset += count
    }
  } else {
    val grouped = orderedOutfield.groupBy { tacticalDepthBucket(it, backLineSize) }
    grouped.keys.sorted().forEach { bucket ->
      grouped[bucket]?.takeIf { it.isNotEmpty() }?.let { rawLines.add(sortLineLeftToRight(it)) }
    }
  }

  return if (isAway) rawLines.reversed() else rawLines
}

private fun isGoalkeeperPlayer(player: MatchLineupPlayer): Boolean {
  val abbr = player.position.trim().uppercase()
  val name = player.positionName.trim().uppercase()
  return abbr == "G" || abbr == "GK" || name.contains("GOALKEEPER")
}

private fun tacticalDepthScore(player: MatchLineupPlayer, backLineSize: Int): Int {
  val abbr = player.position.trim().uppercase()
  val name = player.positionName.trim().uppercase()
  return when {
    isGoalkeeperPlayer(player) -> 0
    abbr in setOf("LB", "RB", "CD", "CB", "CD-L", "CD-R", "CD-C", "CB-L", "CB-R", "LCB", "RCB", "SW", "D", "D-L", "D-R", "D-C") -> 10
    abbr in setOf("LWB", "RWB", "WB-L", "WB-R", "WB") || name.contains("WING BACK") -> if (backLineSize >= 5) 12 else 22
    name.contains("DEFEND") || name.contains("BACK") -> 10
    abbr in setOf("DM", "CDM", "DM-L", "DM-R", "DM-C", "LDM", "RDM") || name.contains("DEFENSIVE MID") -> 20
    abbr in setOf("CM", "CM-L", "CM-R", "CM-C", "LCM", "RCM", "LM", "RM", "M", "M-L", "M-R", "M-C") ||
      name.contains("CENTRAL MID") || name.contains("LEFT MID") || name.contains("RIGHT MID") -> 30
    abbr in setOf("AM", "CAM", "AM-L", "AM-R", "AM-C", "LAM", "RAM", "LW", "RW", "W-L", "W-R") ||
      name.contains("ATTACKING MID") || name.contains("WING") -> 40
    name.contains("MID") -> 32
    abbr in setOf("F", "FW", "CF", "ST", "SS", "LF", "RF", "F-L", "F-R", "F-C") ||
      name.contains("FORWARD") || name.contains("STRIKER") -> 50
    else -> when (player.formationPlace) {
      1 -> 0
      2, 3, 5, 6 -> 10
      4 -> 25
      8 -> 30
      7, 10, 11 -> 40
      9 -> 50
      else -> 35
    }
  }
}

private fun tacticalDepthBucket(player: MatchLineupPlayer, backLineSize: Int): Int {
  return when (tacticalDepthScore(player, backLineSize)) {
    0 -> 0
    in 1..15 -> 1
    in 16..35 -> 2
    in 36..45 -> 3
    else -> 4
  }
}

private fun tacticalFormationPlaceTiebreak(fp: Int): Int = when (fp) {
  1 -> 0
  2, 3, 5, 6 -> 1
  4 -> 2
  8 -> 3
  7, 10, 11 -> 4
  9 -> 5
  else -> 6
}

private fun sortLineLeftToRight(line: List<MatchLineupPlayer>): List<MatchLineupPlayer> {
  if (line.size <= 1) return line
  return line.withIndex()
    .sortedWith(
      compareBy<IndexedValue<MatchLineupPlayer>>(
        { lateralFlankRank(it.value) },
        { it.index },
      ),
    )
    .map { it.value }
}

private fun lateralFlankRank(player: MatchLineupPlayer): Float {
  val abbr = player.position.trim().uppercase()
  val name = player.positionName.trim().uppercase()

  // Explicit side cues (Left = negative -> viewer's left; Right = positive -> viewer's right)
  return when {
    abbr in setOf("LB", "LWB", "LM", "LW", "LF", "AM-L", "F-L", "W-L", "M-L", "D-L", "WB-L", "LAM") ||
      name.contains("LEFT BACK") ||
      name.contains("LEFT WING") ||
      name.contains("LEFT MID") ||
      name.contains("LEFT FORWARD") ||
      name.endsWith(" LEFT") -> -2.0f

    abbr in setOf("CD-L", "CB-L", "LCB", "DM-L", "CM-L", "LDM", "LCM") ||
      name.contains("CENTER LEFT") ||
      name.contains("CENTRE LEFT") -> -1.0f

    abbr in setOf("CD-R", "CB-R", "RCB", "DM-R", "CM-R", "RDM", "RCM") ||
      name.contains("CENTER RIGHT") ||
      name.contains("CENTRE RIGHT") -> 1.0f

    abbr in setOf("RB", "RWB", "RM", "RW", "RF", "AM-R", "F-R", "W-R", "M-R", "D-R", "WB-R", "RAM") ||
      name.contains("RIGHT BACK") ||
      name.contains("RIGHT WING") ||
      name.contains("RIGHT MID") ||
      name.contains("RIGHT FORWARD") ||
      name.endsWith(" RIGHT") -> 2.0f

    abbr.endsWith("-L") -> -1.5f
    abbr.endsWith("-R") -> 1.5f

    else -> when (player.formationPlace) {
      3 -> -2.0f
      11 -> -1.8f
      6 -> -1.0f
      4 -> -0.6f
      5 -> 1.0f
      8 -> 0.6f
      7 -> 1.8f
      2 -> 2.0f
      else -> 0.0f
    }
  }
}
