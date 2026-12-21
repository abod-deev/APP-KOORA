package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.LeagueStandingEntry
import com.example.domain.model.LeagueStandingGroup
import com.example.domain.model.TeamInfo
import com.example.ui.theme.LocalMalaebColors
import com.example.ui.theme.MalaebRadius
import com.example.ui.theme.MalaebSpacing
import com.example.ui.theme.tabularNumeric
import com.example.ui.viewmodel.LeagueStandingsUiState

private enum class StandingHighlightKind {
  NONE,
  HOME_TEAM,
  AWAY_TEAM,
  FAVORITE,
}

@Composable
fun LeagueStandingsContent(
  standingsUiState: LeagueStandingsUiState,
  favoriteTeamIds: Set<String>,
  leagueSlug: String,
  onRetry: () -> Unit,
  onTeamClick: (teamId: String, teamName: String, teamLogoUrl: String?, leagueSlug: String) -> Unit,
  highlightHomeTeam: TeamInfo? = null,
  highlightAwayTeam: TeamInfo? = null,
  listTestTag: String = "league_standings_list",
) {
  val tokens = LocalMalaebColors.current
  when (standingsUiState) {
    is LeagueStandingsUiState.Loading -> {
      MalaebSkeletonFeed(includeFeaturedSkeleton = false)
    }

    is LeagueStandingsUiState.Error -> {
      MalaebErrorState(onRetry = onRetry)
    }

    is LeagueStandingsUiState.Success -> {
      val groups = standingsUiState.data.groups
      if (groups.isEmpty()) {
        MalaebEmptyState(
          icon = Icons.Outlined.EmojiEvents,
          title = stringResource(R.string.tab_standings),
          description = stringResource(R.string.standings_empty_desc),
        )
        return
      }

      LazyColumn(
        contentPadding = PaddingValues(
          horizontal = MalaebSpacing.lg,
          vertical = MalaebSpacing.md,
        ),
        verticalArrangement = Arrangement.spacedBy(MalaebSpacing.md),
        modifier = Modifier
          .fillMaxSize()
          .testTag(listTestTag),
      ) {
        items(
          items = groups.withIndex().toList(),
          key = { (idx, g) -> "group_${idx}_${g.groupName ?: "main"}" },
        ) { (_, group) ->
          StandingGroupCard(
            group = group,
            favoriteTeamIds = favoriteTeamIds,
            highlightHomeTeam = highlightHomeTeam,
            highlightAwayTeam = highlightAwayTeam,
            onTeamClick = { entry ->
              onTeamClick(entry.teamId, entry.teamArabicName, entry.teamLogoUrl, leagueSlug)
            },
          )
        }
      }
    }
  }
}

@Composable
private fun StandingGroupCard(
  group: LeagueStandingGroup,
  favoriteTeamIds: Set<String>,
  highlightHomeTeam: TeamInfo?,
  highlightAwayTeam: TeamInfo?,
  onTeamClick: (LeagueStandingEntry) -> Unit,
) {
  val tokens = LocalMalaebColors.current
  Column(modifier = Modifier.fillMaxWidth()) {
    if (!group.groupName.isNullOrBlank()) {
      Text(
        text = group.groupName,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = tokens.textSecondary,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
      )
    }

    Surface(
      shape = RoundedCornerShape(MalaebRadius.lg),
      color = tokens.surface,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .background(tokens.surfaceElevated.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
          Text(
            text = stringResource(R.string.standings_col_rank),
            style = MaterialTheme.typography.labelSmall.tabularNumeric(),
            color = tokens.textTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(22.dp),
          )
          Text(
            text = stringResource(R.string.standings_col_team),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textTertiary,
            modifier = Modifier
              .weight(1f)
              .padding(horizontal = 6.dp),
          )
          StandingStatHeaderCell(text = stringResource(R.string.standings_col_played), width = 22.dp)
          StandingStatHeaderCell(text = stringResource(R.string.standings_col_won), width = 22.dp)
          StandingStatHeaderCell(text = stringResource(R.string.standings_col_drawn), width = 22.dp)
          StandingStatHeaderCell(text = stringResource(R.string.standings_col_lost), width = 22.dp)
          StandingStatHeaderCell(text = stringResource(R.string.standings_col_gd), width = 28.dp)
          StandingStatHeaderCell(
            text = stringResource(R.string.standings_col_pts),
            width = 28.dp,
            color = tokens.brandAccent,
          )
        }

        HorizontalDivider(thickness = 0.75.dp, color = tokens.divider)

        group.entries.forEachIndexed { idx, entry ->
          val highlightKind = when {
            matchesEntryTeam(entry, highlightHomeTeam) -> StandingHighlightKind.HOME_TEAM
            matchesEntryTeam(entry, highlightAwayTeam) -> StandingHighlightKind.AWAY_TEAM
            entry.teamId in favoriteTeamIds -> StandingHighlightKind.FAVORITE
            else -> StandingHighlightKind.NONE
          }
          StandingTeamRow(
            entry = entry,
            isFavorite = entry.teamId in favoriteTeamIds,
            highlightKind = highlightKind,
            onClick = { onTeamClick(entry) },
          )
          if (idx < group.entries.lastIndex) {
            HorizontalDivider(
              thickness = 0.5.dp,
              color = tokens.divider,
              modifier = Modifier.padding(horizontal = MalaebSpacing.sm),
            )
          }
        }
      }
    }
  }
}

private fun matchesEntryTeam(entry: LeagueStandingEntry, team: TeamInfo?): Boolean {
  if (team == null) return false
  if (entry.teamId.isNotBlank() && team.id.isNotBlank() && entry.teamId == team.id) {
    return true
  }
  return entry.teamArabicName.isNotBlank() &&
    entry.teamArabicName.equals(team.arabicName, ignoreCase = true)
}

@Composable
private fun StandingStatHeaderCell(
  text: String,
  width: Dp,
  color: Color = LocalMalaebColors.current.textTertiary,
) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelSmall.copy(
      fontWeight = FontWeight.Bold,
      fontSize = 10.5.sp,
    ),
    color = color,
    textAlign = TextAlign.Center,
    modifier = Modifier.width(width),
  )
}

@Composable
private fun StandingTeamRow(
  entry: LeagueStandingEntry,
  isFavorite: Boolean,
  highlightKind: StandingHighlightKind,
  onClick: () -> Unit,
) {
  val tokens = LocalMalaebColors.current
  val gdText = if (entry.goalDifference > 0) "+${entry.goalDifference}" else entry.goalDifference.toString()
  val gdColor = when {
    entry.goalDifference > 0 -> tokens.winAccent
    entry.goalDifference < 0 -> tokens.liveAccent
    else -> tokens.textSecondary
  }

  val rowBg = when (highlightKind) {
    StandingHighlightKind.HOME_TEAM -> tokens.brandSubtle.copy(alpha = if (tokens.isDark) 0.78f else 0.90f)
    StandingHighlightKind.AWAY_TEAM -> tokens.tealSubtle.copy(alpha = if (tokens.isDark) 0.78f else 0.88f)
    StandingHighlightKind.FAVORITE,
    StandingHighlightKind.NONE -> Color.Transparent
  }
  val isMatchHighlighted =
    highlightKind == StandingHighlightKind.HOME_TEAM || highlightKind == StandingHighlightKind.AWAY_TEAM
  val highlightAccent = when (highlightKind) {
    StandingHighlightKind.HOME_TEAM -> tokens.brandAccent
    StandingHighlightKind.AWAY_TEAM -> tokens.tealAccent
    else -> null
  }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .clickable(
        role = Role.Button,
        onClickLabel = stringResource(R.string.cd_open_team_season, entry.teamArabicName),
        onClick = onClick,
      )
      .background(rowBg)
      .padding(horizontal = 10.dp, vertical = 10.dp)
      .testTag(
        when (highlightKind) {
          StandingHighlightKind.HOME_TEAM -> "standing_row_highlighted_home_${entry.teamId}"
          StandingHighlightKind.AWAY_TEAM -> "standing_row_highlighted_away_${entry.teamId}"
          else -> "standing_row_${entry.teamId}"
        },
      ),
  ) {
    Text(
      text = entry.rank.toString(),
      style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(
        fontWeight = FontWeight.Bold,
      ),
      color = highlightAccent ?: tokens.textSecondary,
      textAlign = TextAlign.Center,
      modifier = Modifier.width(22.dp),
    )

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier
        .weight(1f)
        .padding(horizontal = 6.dp),
    ) {
      TeamCrest(
        logoUrl = entry.teamLogoUrl,
        fallbackCode = "",
        contentDescription = entry.teamArabicName,
        teamId = entry.teamId,
        size = 20.dp,
      )
      Text(
        text = entry.teamArabicName,
        style = MaterialTheme.typography.bodySmall.copy(
          fontWeight = if (isMatchHighlighted || isFavorite) FontWeight.Bold else FontWeight.Medium,
        ),
        color = highlightAccent ?: tokens.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false),
      )
      if (isFavorite) {
        Icon(
          imageVector = Icons.Filled.Star,
          contentDescription = null,
          tint = tokens.goldAccent,
          modifier = Modifier.size(12.dp),
        )
      }
    }

    StandingStatValueCell(
      value = entry.played.toString(),
      width = 22.dp,
      color = if (isMatchHighlighted) tokens.textPrimary else tokens.textSecondary,
    )
    StandingStatValueCell(value = entry.won.toString(), width = 22.dp, color = tokens.winAccent)
    StandingStatValueCell(value = entry.drawn.toString(), width = 22.dp, color = tokens.drawAccent)
    StandingStatValueCell(value = entry.lost.toString(), width = 22.dp, color = tokens.liveAccent)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Text(
        text = gdText,
        style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(fontSize = 11.sp),
        color = gdColor,
        textAlign = TextAlign.Center,
        modifier = Modifier.width(28.dp),
      )
    }
    Text(
      text = entry.points.toString(),
      style = MaterialTheme.typography.labelMedium.tabularNumeric().copy(
        fontWeight = FontWeight.Bold,
      ),
      color = highlightAccent ?: tokens.brandAccent,
      textAlign = TextAlign.Center,
      modifier = Modifier.width(28.dp),
    )
  }
}

@Composable
private fun StandingStatValueCell(
  value: String,
  width: Dp,
  color: Color = LocalMalaebColors.current.textSecondary,
) {
  Text(
    text = value,
    style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(fontSize = 11.sp),
    color = color,
    textAlign = TextAlign.Center,
    modifier = Modifier.width(width),
  )
}
