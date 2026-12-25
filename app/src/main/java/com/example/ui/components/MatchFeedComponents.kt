package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.LeagueGroup
import com.example.domain.model.MatchEventType
import com.example.domain.model.MatchFilter
import com.example.domain.model.MatchItem
import com.example.domain.model.MatchStatus
import com.example.domain.model.MatchStatusCounts
import com.example.domain.model.TeamInfo
import com.example.ui.theme.LocalMalaebColors
import com.example.ui.theme.MalaebRadius
import com.example.ui.theme.MalaebSpacing
import com.example.ui.theme.tabularNumeric

@Composable
fun ExpandableInstantSearchBar(
  visible: Boolean,
  query: String,
  suggestions: List<String>,
  onQueryChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  val focusManager = LocalFocusManager.current
  AnimatedVisibility(visible = visible, modifier = modifier) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = MalaebSpacing.sm),
    ) {
      Surface(
        shape = RoundedCornerShape(MalaebRadius.pill),
        color = tokens.surfaceElevated,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = MalaebSpacing.lg),
      ) {
        TextField(
          value = query,
          onValueChange = onQueryChange,
          placeholder = {
            Text(
              text = stringResource(R.string.instant_search_placeholder),
              style = MaterialTheme.typography.bodyMedium,
              color = tokens.textTertiary,
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Outlined.Search,
              contentDescription = null,
              tint = tokens.brandAccent,
              modifier = Modifier.size(19.dp),
            )
          },
          trailingIcon = {
            if (query.isNotEmpty()) {
              IconButton(onClick = { onQueryChange("") }) {
                Icon(
                  imageVector = Icons.Outlined.Close,
                  contentDescription = stringResource(R.string.cd_close_search),
                  tint = tokens.textSecondary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
          textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.textPrimary),
          colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = tokens.brandAccent,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("search_input"),
        )
      }

      if (query.isBlank() && suggestions.isNotEmpty()) {
        Spacer(modifier = Modifier.height(MalaebSpacing.sm))
        LazyRow(
          contentPadding = PaddingValues(horizontal = MalaebSpacing.lg),
          horizontalArrangement = Arrangement.spacedBy(MalaebSpacing.xs),
          modifier = Modifier.fillMaxWidth(),
        ) {
          items(suggestions, key = { "suggest_$it" }) { suggestion ->
            Surface(
              onClick = { onQueryChange(suggestion) },
              shape = RoundedCornerShape(MalaebRadius.pill),
              color = tokens.surface,
            ) {
              Text(
                text = suggestion,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.textSecondary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun UnifiedFilterStrip(
  selectedFilter: MatchFilter,
  counts: MatchStatusCounts,
  onlyFavorites: Boolean,
  favoritesCount: Int,
  onSelectFilter: (MatchFilter) -> Unit,
  onToggleOnlyFavorites: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  val statusItems = listOf(
    Triple(MatchFilter.ALL, stringResource(R.string.filter_all), counts.all),
    Triple(MatchFilter.LIVE, stringResource(R.string.filter_live), counts.live),
    Triple(MatchFilter.UPCOMING, stringResource(R.string.filter_upcoming), counts.upcoming),
    Triple(MatchFilter.FINISHED, stringResource(R.string.filter_finished), counts.finished),
  )

  LazyRow(
    contentPadding = PaddingValues(horizontal = MalaebSpacing.lg, vertical = MalaebSpacing.sm),
    horizontalArrangement = Arrangement.spacedBy(MalaebSpacing.xs + 2.dp),
    modifier = modifier
      .fillMaxWidth()
      .testTag("unified_filter_strip"),
  ) {
    // 1. All & Live status pills first
    items(statusItems.take(2), key = { it.first.name }) { (filter, label, count) ->
      val isSelected = !onlyFavorites && filter == selectedFilter
      val isLive = filter == MatchFilter.LIVE
      val (accentColor, subtleColor) = if (isLive) {
        tokens.liveAccent to tokens.liveSubtle
      } else {
        tokens.brandAccent to tokens.brandSubtle
      }
      FilterPillItem(
        label = label,
        count = count,
        selected = isSelected,
        isLive = isLive && count > 0,
        activeAccent = accentColor,
        activeSubtle = subtleColor,
        onClick = {
          if (onlyFavorites) onToggleOnlyFavorites()
          onSelectFilter(filter)
        },
        modifier = Modifier.testTag("filter_tab_${filter.name.lowercase()}"),
      )
    }

    // 2. Integrated Favorites Filter Pill
    item(key = "favorites_pill") {
      val bgColor by animateColorAsState(
        targetValue = if (onlyFavorites) tokens.goldSubtle else tokens.surface,
        label = "fav_pill_bg",
      )
      Surface(
        onClick = onToggleOnlyFavorites,
        shape = RoundedCornerShape(MalaebRadius.pill),
        color = bgColor,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("favorites_filter_chip"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
          Icon(
            imageVector = if (onlyFavorites) Icons.Filled.Star else Icons.Outlined.StarOutline,
            contentDescription = null,
            tint = if (onlyFavorites) tokens.goldAccent else tokens.textSecondary,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = stringResource(R.string.favorites_filter_label),
            style = MaterialTheme.typography.labelMedium,
            color = if (onlyFavorites) tokens.goldAccent else tokens.textSecondary,
            fontWeight = if (onlyFavorites) FontWeight.Bold else FontWeight.Medium,
          )
          if (favoritesCount > 0) {
            Text(
              text = favoritesCount.toString(),
              style = MaterialTheme.typography.labelSmall.tabularNumeric(),
              color = if (onlyFavorites) tokens.goldAccent else tokens.textTertiary,
            )
          }
        }
      }
    }

    // 3. Upcoming & Finished status pills
    items(statusItems.drop(2), key = { it.first.name }) { (filter, label, count) ->
      val isSelected = !onlyFavorites && filter == selectedFilter
      val (accentColor, subtleColor) = if (filter == MatchFilter.FINISHED) {
        tokens.winAccent to tokens.winSubtle
      } else {
        tokens.tealAccent to tokens.tealSubtle
      }
      FilterPillItem(
        label = label,
        count = count,
        selected = isSelected,
        isLive = false,
        activeAccent = accentColor,
        activeSubtle = subtleColor,
        onClick = {
          if (onlyFavorites) onToggleOnlyFavorites()
          onSelectFilter(filter)
        },
        modifier = Modifier.testTag("filter_tab_${filter.name.lowercase()}"),
      )
    }
  }
}

@Composable
private fun FilterPillItem(
  label: String,
  count: Int,
  selected: Boolean,
  isLive: Boolean,
  activeAccent: Color,
  activeSubtle: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  val bg by animateColorAsState(
    targetValue = if (selected) activeSubtle else tokens.surface,
    label = "filter_pill_bg",
  )

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(MalaebRadius.pill),
    color = bg,
    modifier = modifier.minimumInteractiveComponentSize(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
    ) {
      if (isLive) {
        LivePulseDot(color = tokens.liveAccent, size = 5.dp)
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) activeAccent else tokens.textSecondary,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
      )
      if (count > 0) {
        Text(
          text = count.toString(),
          style = MaterialTheme.typography.labelSmall.tabularNumeric(),
          color = if (selected) activeAccent else tokens.textTertiary,
        )
      }
    }
  }
}

@Composable
fun CompetitionContainer(
  group: LeagueGroup,
  selectedMatchId: String?,
  favoriteTeamIds: Set<String> = emptySet(),
  onHideLeague: () -> Unit,
  onLeagueClick: (() -> Unit)? = null,
  onMatchClick: (MatchItem) -> Unit,
  modifier: Modifier = Modifier,
  showMenuActions: Boolean = true,
) {
  val tokens = LocalMalaebColors.current
  var menuExpanded by remember { mutableStateOf(false) }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = MalaebSpacing.lg),
  ) {
    // Minimal Borderless Section Header directly on Canvas (tappable to open full season matches)
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 2.dp, end = 0.dp, bottom = 6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .weight(1f)
          .clip(RoundedCornerShape(MalaebRadius.sm))
          .clickable(enabled = onLeagueClick != null) { onLeagueClick?.invoke() }
          .padding(vertical = 4.dp)
          .testTag("league_header_${group.leagueSlug}"),
      ) {
        LeagueLogoBadge(
          logoUrl = group.leagueLogoUrl,
          contentDescription = group.leagueArabicName,
          size = 20.dp,
          leagueSlug = group.leagueSlug,
        )
        Spacer(modifier = Modifier.width(MalaebSpacing.sm))
        Text(
          text = group.leagueArabicName,
          style = MaterialTheme.typography.titleSmall,
          color = tokens.textPrimary,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (onLeagueClick != null) {
          Spacer(modifier = Modifier.width(2.dp))
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = stringResource(R.string.cd_open_league_season),
            tint = tokens.textTertiary,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      if (showMenuActions) {
        Box {
          IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier
              .size(36.dp)
              .testTag("league_menu_${group.leagueSlug}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.MoreHoriz,
              contentDescription = stringResource(R.string.cd_more_options),
              tint = tokens.textTertiary,
              modifier = Modifier.size(18.dp),
            )
          }
          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = tokens.surfaceElevated,
          ) {
            DropdownMenuItem(
              text = {
                Text(
                  text = stringResource(R.string.cd_hide_league),
                  style = MaterialTheme.typography.bodyMedium,
                )
              },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.VisibilityOff,
                  contentDescription = null,
                  tint = tokens.textSecondary,
                )
              },
              onClick = {
                menuExpanded = false
                onHideLeague()
              },
              modifier = Modifier.testTag("hide_league_${group.leagueSlug}"),
            )
          }
        }
      }
    }

    // Clean Borderless Tonal Surface Block
    Surface(
      shape = RoundedCornerShape(MalaebRadius.lg),
      color = tokens.surface,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        group.matches.forEachIndexed { index, match ->
          MatchRow(
            match = match,
            isSelected = selectedMatchId == match.id,
            isHomeFavorite = match.homeTeam.id in favoriteTeamIds,
            isAwayFavorite = match.awayTeam.id in favoriteTeamIds,
            onClick = { onMatchClick(match) },
          )
          if (index < group.matches.lastIndex) {
            HorizontalDivider(
              thickness = 0.5.dp,
              color = tokens.divider,
              modifier = Modifier.padding(horizontal = MalaebSpacing.lg),
            )
          }
        }
      }
    }
  }
}

@Composable
fun MatchRow(
  match: MatchItem,
  isSelected: Boolean = false,
  isHomeFavorite: Boolean = false,
  isAwayFavorite: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current

  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(if (isSelected) tokens.brandSubtle.copy(alpha = 0.5f) else Color.Transparent)
      .clickable(onClick = onClick)
      .padding(horizontal = MalaebSpacing.lg, vertical = 14.dp)
      .testTag("match_card_${match.id}"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      MatchTeamSide(
        team = match.homeTeam,
        isFavorite = isHomeFavorite,
        alignTowardCenterEnd = true,
        modifier = Modifier.weight(1f),
      )

      MatchScoreCenter(
        match = match,
        modifier = Modifier.width(82.dp),
      )

      MatchTeamSide(
        team = match.awayTeam,
        isFavorite = isAwayFavorite,
        alignTowardCenterEnd = false,
        modifier = Modifier.weight(1f),
      )
    }

    val goalsSummary = remember(match.id, match.keyEvents) {
      match.keyEvents
        .asSequence()
        .filter {
          it.type == MatchEventType.GOAL ||
            it.type == MatchEventType.PENALTY_GOAL ||
            it.type == MatchEventType.OWN_GOAL
        }
        .take(3)
        .joinToString("  •  ") { "${it.playerName} ${it.clock}" }
    }
    if (goalsSummary.isNotEmpty()) {
      Spacer(modifier = Modifier.height(5.dp))
      Text(
        text = goalsSummary,
        style = MaterialTheme.typography.labelSmall,
        color = tokens.textTertiary,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

@Composable
private fun MatchTeamSide(
  team: TeamInfo,
  isFavorite: Boolean,
  alignTowardCenterEnd: Boolean,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = if (alignTowardCenterEnd) Arrangement.End else Arrangement.Start,
    modifier = modifier,
  ) {
    if (alignTowardCenterEnd) {
      if (isFavorite) {
        Icon(
          imageVector = Icons.Filled.Star,
          contentDescription = null,
          tint = tokens.goldAccent,
          modifier = Modifier
            .padding(end = 4.dp)
            .size(11.dp),
        )
      }
      Text(
        text = team.arabicName,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = if (team.isWinner || isFavorite) FontWeight.Bold else FontWeight.Medium,
        color = if (team.isWinner) tokens.textPrimary else tokens.textPrimary.copy(alpha = 0.9f),
        textAlign = TextAlign.End,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false),
      )
      Spacer(modifier = Modifier.width(MalaebSpacing.sm))
      TeamCrest(
        logoUrl = team.logoUrl,
        fallbackCode = team.abbreviation,
        contentDescription = team.arabicName,
        teamId = team.id,
        size = 28.dp,
      )
    } else {
      TeamCrest(
        logoUrl = team.logoUrl,
        fallbackCode = team.abbreviation,
        contentDescription = team.arabicName,
        teamId = team.id,
        size = 28.dp,
      )
      Spacer(modifier = Modifier.width(MalaebSpacing.sm))
      Text(
        text = team.arabicName,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = if (team.isWinner || isFavorite) FontWeight.Bold else FontWeight.Medium,
        color = if (team.isWinner) tokens.textPrimary else tokens.textPrimary.copy(alpha = 0.9f),
        textAlign = TextAlign.Start,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false),
      )
      if (isFavorite) {
        Icon(
          imageVector = Icons.Filled.Star,
          contentDescription = null,
          tint = tokens.goldAccent,
          modifier = Modifier
            .padding(start = 4.dp)
            .size(11.dp),
        )
      }
    }
  }
}

@Composable
private fun MatchScoreCenter(
  match: MatchItem,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.padding(horizontal = MalaebSpacing.xs),
  ) {
    when (match.status) {
      MatchStatus.LIVE -> {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Text(
            text = (match.homeTeam.score ?: 0).toString(),
            style = MaterialTheme.typography.titleLarge.tabularNumeric().copy(
              fontWeight = FontWeight.Bold,
              fontSize = 18.sp,
            ),
            color = tokens.textPrimary,
          )
          Text(
            text = "-",
            style = MaterialTheme.typography.titleMedium.tabularNumeric(),
            color = tokens.textTertiary,
          )
          Text(
            text = (match.awayTeam.score ?: 0).toString(),
            style = MaterialTheme.typography.titleLarge.tabularNumeric().copy(
              fontWeight = FontWeight.Bold,
              fontSize = 18.sp,
            ),
            color = tokens.textPrimary,
          )
        }
        Spacer(modifier = Modifier.height(2.dp))
        val liveClockText = rememberLiveClockDisplay(match)
        val isClockNumeric = remember(liveClockText) {
          com.example.domain.model.isRunningLiveClock(liveClockText)
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          LivePulseDot(color = tokens.liveAccent, size = 5.dp)
          CompositionLocalProvider(
            LocalLayoutDirection provides if (isClockNumeric) LayoutDirection.Ltr else LocalLayoutDirection.current,
          ) {
            Text(
              text = liveClockText,
              style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(
                fontWeight = FontWeight.Bold,
              ),
              color = tokens.liveAccent,
              maxLines = 1,
            )
          }
        }
      }

      MatchStatus.FINISHED -> {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Text(
            text = (match.homeTeam.score ?: 0).toString(),
            style = MaterialTheme.typography.titleLarge.tabularNumeric().copy(
              fontWeight = FontWeight.Bold,
              fontSize = 17.sp,
            ),
            color = if (match.homeTeam.isWinner) tokens.textPrimary else tokens.textSecondary,
          )
          Text(
            text = "-",
            style = MaterialTheme.typography.bodyMedium.tabularNumeric(),
            color = tokens.textTertiary,
          )
          Text(
            text = (match.awayTeam.score ?: 0).toString(),
            style = MaterialTheme.typography.titleLarge.tabularNumeric().copy(
              fontWeight = FontWeight.Bold,
              fontSize = 17.sp,
            ),
            color = if (match.awayTeam.isWinner) tokens.textPrimary else tokens.textSecondary,
          )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = match.minuteDisplay,
          style = MaterialTheme.typography.labelSmall,
          color = tokens.textTertiary,
        )
      }

      MatchStatus.UPCOMING -> {
        val (timeDigits, periodLabel) = remember(match.kickoffTimeFormatted) {
          val parts = match.kickoffTimeFormatted.trim().split(" ", limit = 2)
          parts.getOrNull(0).orEmpty() to parts.getOrNull(1).orEmpty()
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
          Text(
            text = timeDigits,
            style = MaterialTheme.typography.titleMedium.tabularNumeric().copy(
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
            ),
            color = tokens.tealAccent,
            maxLines = 1,
          )
        }
        if (periodLabel.isNotEmpty()) {
          Text(
            text = periodLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = tokens.textSecondary,
            maxLines = 1,
          )
        }
      }

      MatchStatus.POSTPONED -> {
        Text(
          text = stringResource(R.string.status_postponed),
          style = MaterialTheme.typography.labelMedium,
          color = tokens.upcomingAccent,
        )
      }

      MatchStatus.CANCELED -> {
        Text(
          text = stringResource(R.string.status_canceled),
          style = MaterialTheme.typography.labelMedium,
          color = tokens.liveAccent,
        )
      }

      MatchStatus.SUSPENDED,
      MatchStatus.ABANDONED,
      MatchStatus.UNKNOWN -> {
        val homeScore = match.homeTeam.score
        val awayScore = match.awayTeam.score
        if (homeScore != null && awayScore != null) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Text(
              text = homeScore.toString(),
              style = MaterialTheme.typography.titleMedium.tabularNumeric().copy(
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
              ),
              color = tokens.textSecondary,
            )
            Text(
              text = "-",
              style = MaterialTheme.typography.bodyMedium.tabularNumeric(),
              color = tokens.textTertiary,
            )
            Text(
              text = awayScore.toString(),
              style = MaterialTheme.typography.titleMedium.tabularNumeric().copy(
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
              ),
              color = tokens.textSecondary,
            )
          }
          Spacer(modifier = Modifier.height(2.dp))
        }
        val statusRes = when (match.status) {
          MatchStatus.ABANDONED -> R.string.status_abandoned
          MatchStatus.UNKNOWN -> R.string.status_unknown
          else -> R.string.status_suspended
        }
        val statusColor = when (match.status) {
          MatchStatus.ABANDONED -> tokens.liveAccent
          MatchStatus.UNKNOWN -> tokens.textSecondary
          else -> tokens.upcomingAccent
        }
        Text(
          text = stringResource(statusRes),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = statusColor,
        )
      }
    }
  }
}
