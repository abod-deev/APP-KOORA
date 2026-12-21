package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.MatchFilter
import com.example.domain.model.MatchItem
import com.example.domain.model.MatchStatus
import com.example.domain.model.MatchStatusCounts
import com.example.domain.model.TeamCompetitionOption
import com.example.domain.model.TeamSeasonSummary
import com.example.ui.components.LeagueLogoBadge
import com.example.ui.components.LivePulseDot
import com.example.ui.components.MalaebEmptyState
import com.example.ui.components.MalaebErrorState
import com.example.ui.components.MalaebSkeletonFeed
import com.example.ui.components.MatchRow
import com.example.ui.components.TeamCrest
import com.example.ui.theme.LocalMalaebColors
import com.example.ui.theme.MalaebRadius
import com.example.ui.theme.MalaebSpacing
import com.example.ui.theme.tabularNumeric
import com.example.ui.viewmodel.TeamMatchesScreenState
import com.example.ui.viewmodel.TeamMatchesUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamMatchesScreen(
  state: TeamMatchesScreenState,
  selectedMatchId: String? = null,
  favoriteTeamIds: Set<String> = emptySet(),
  onToggleFavoriteTeam: (String, String?, String?) -> Unit = { _, _, _ -> },
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onSelectFilter: (MatchFilter) -> Unit,
  onSelectCompetition: (String?) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onMatchClick: (MatchItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val tokens = LocalMalaebColors.current
  val focusManager = LocalFocusManager.current
  val success = state.uiState as? TeamMatchesUiState.Success
  val isFavorite = state.teamId in favoriteTeamIds
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val favAddedMsg = stringResource(R.string.favorite_team_added)
  val favRemovedMsg = stringResource(R.string.favorite_team_removed)

  Scaffold(
    containerColor = tokens.canvas,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    modifier = modifier.fillMaxSize(),
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .navigationBarsPadding(),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(tokens.canvas)
          .statusBarsPadding(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MalaebSpacing.xs, vertical = MalaebSpacing.xs),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("team_season_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
              tint = tokens.textPrimary,
              modifier = Modifier.size(20.dp),
            )
          }

          TeamCrest(
            logoUrl = state.teamLogoUrl,
            fallbackCode = state.teamArabicName.take(2),
            contentDescription = state.teamArabicName,
            teamId = state.teamId,
            size = 30.dp,
          )
          Spacer(modifier = Modifier.width(MalaebSpacing.sm))

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = state.teamArabicName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = tokens.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val subtitle = if (success != null) {
              stringResource(R.string.team_season_matches_count, success.totalMatchesCount)
            } else {
              stringResource(R.string.team_season_subtitle)
            }
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = tokens.tealAccent,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          IconButton(
            onClick = {
              val wasFav = isFavorite
              onToggleFavoriteTeam(state.teamId, state.teamArabicName, state.teamLogoUrl)
              scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                  message = String.format(
                    if (wasFav) favRemovedMsg else favAddedMsg,
                    state.teamArabicName,
                  ),
                  duration = SnackbarDuration.Short,
                )
              }
            },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("team_season_favorite_button"),
          ) {
            Icon(
              imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
              contentDescription = stringResource(
                if (isFavorite) R.string.cd_unfavorite_team else R.string.cd_favorite_team,
              ),
              tint = if (isFavorite) tokens.goldAccent else tokens.textSecondary,
              modifier = Modifier.size(20.dp),
            )
          }

          IconButton(
            onClick = onRefresh,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("team_season_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Refresh,
              contentDescription = stringResource(R.string.cd_refresh),
              tint = tokens.textPrimary,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        // Inline Opponent / Competition Search
        Surface(
          shape = RoundedCornerShape(MalaebRadius.pill),
          color = tokens.surfaceElevated,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MalaebSpacing.lg)
            .padding(bottom = MalaebSpacing.xs),
        ) {
          TextField(
            value = state.searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = {
              Text(
                text = stringResource(R.string.team_season_search_hint),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textTertiary,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = tokens.tealAccent,
                modifier = Modifier.size(18.dp),
              )
            },
            trailingIcon = {
              if (state.searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchQueryChange("") }) {
                  Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.cd_close_search),
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            textStyle = MaterialTheme.typography.bodySmall.copy(color = tokens.textPrimary),
            colors = TextFieldDefaults.colors(
              focusedContainerColor = Color.Transparent,
              unfocusedContainerColor = Color.Transparent,
              focusedIndicatorColor = Color.Transparent,
              unfocusedIndicatorColor = Color.Transparent,
              cursorColor = tokens.tealAccent,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("team_season_search_input"),
          )
        }

        // Competitions Strip across different leagues/cups
        val competitions = success?.competitions.orEmpty()
        if (competitions.size > 1) {
          TeamCompetitionsFilterStrip(
            competitions = competitions,
            totalCount = success?.totalMatchesCount ?: 0,
            selectedSlug = state.selectedCompetitionSlug,
            onSelectCompetition = onSelectCompetition,
          )
        }

        // Multi-Color Match Status Filter Strip
        TeamSeasonStatusFilterStrip(
          selectedFilter = state.selectedFilter,
          counts = success?.counts ?: MatchStatusCounts(),
          onSelectFilter = onSelectFilter,
        )

        HorizontalDivider(thickness = 0.5.dp, color = tokens.divider)
      }

      PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
      ) {
        when (val ui = state.uiState) {
          is TeamMatchesUiState.Loading -> {
            MalaebSkeletonFeed(includeFeaturedSkeleton = false)
          }

          is TeamMatchesUiState.Error -> {
            MalaebErrorState(onRetry = onRefresh)
          }

          is TeamMatchesUiState.Success -> {
            if (ui.dayGroups.isEmpty()) {
              val hasActiveFilter = state.searchQuery.isNotBlank() ||
                state.selectedFilter != MatchFilter.ALL ||
                state.selectedCompetitionSlug != null
              MalaebEmptyState(
                icon = Icons.Outlined.SportsSoccer,
                title = stringResource(R.string.empty_matches_title),
                description = if (state.searchQuery.isNotBlank()) {
                  stringResource(R.string.empty_search_desc)
                } else {
                  stringResource(R.string.team_season_empty_desc)
                },
                primaryActionLabel = if (hasActiveFilter) {
                  stringResource(R.string.show_all_matches)
                } else {
                  null
                },
                onPrimaryAction = {
                  onSearchQueryChange("")
                  onSelectCompetition(null)
                  onSelectFilter(MatchFilter.ALL)
                },
              )
            } else {
              LazyColumn(
                contentPadding = PaddingValues(
                  horizontal = MalaebSpacing.lg,
                  vertical = MalaebSpacing.md,
                ),
                verticalArrangement = Arrangement.spacedBy(MalaebSpacing.md),
                modifier = Modifier
                  .fillMaxSize()
                  .testTag("team_season_matches_list"),
              ) {
                if (ui.seasonSummary.played > 0) {
                  item(key = "team_season_summary") {
                    TeamSeasonSummaryCard(summary = ui.seasonSummary)
                  }
                }

                items(
                  items = ui.dayGroups,
                  key = { it.day.toApiDateParam() },
                ) { dayGroup ->
                  Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                      text = dayGroup.headerLabel,
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                      color = tokens.textSecondary,
                      modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    )
                    Surface(
                      shape = RoundedCornerShape(MalaebRadius.lg),
                      color = tokens.surface,
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Column(modifier = Modifier.fillMaxWidth()) {
                        dayGroup.matches.forEachIndexed { idx, match ->
                          TeamSeasonMatchCardContent(
                            match = match,
                            teamId = state.teamId,
                            isSelected = selectedMatchId == match.id,
                            isHomeFavorite = match.homeTeam.id in favoriteTeamIds,
                            isAwayFavorite = match.awayTeam.id in favoriteTeamIds,
                            onClick = { onMatchClick(match) },
                          )
                          if (idx < dayGroup.matches.lastIndex) {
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
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TeamSeasonSummaryCard(summary: TeamSeasonSummary) {
  val tokens = LocalMalaebColors.current
  Surface(
    shape = RoundedCornerShape(MalaebRadius.lg),
    color = tokens.surface,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("team_season_summary_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(MalaebSpacing.md),
    ) {
      Text(
        text = stringResource(R.string.team_season_summary_title),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = tokens.textSecondary,
      )
      Spacer(modifier = Modifier.height(MalaebSpacing.sm))
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        TeamSummaryStatPill(
          label = stringResource(R.string.team_summary_played),
          value = summary.played.toString(),
          accent = tokens.tealAccent,
          subtle = tokens.tealSubtle,
          modifier = Modifier.weight(1f),
        )
        TeamSummaryStatPill(
          label = stringResource(R.string.team_result_win),
          value = summary.wins.toString(),
          accent = tokens.winAccent,
          subtle = tokens.winSubtle,
          modifier = Modifier.weight(1f),
        )
        TeamSummaryStatPill(
          label = stringResource(R.string.team_result_draw),
          value = summary.draws.toString(),
          accent = tokens.drawAccent,
          subtle = tokens.drawSubtle,
          modifier = Modifier.weight(1f),
        )
        TeamSummaryStatPill(
          label = stringResource(R.string.team_result_loss),
          value = summary.losses.toString(),
          accent = tokens.liveAccent,
          subtle = tokens.liveSubtle,
          modifier = Modifier.weight(1f),
        )
        TeamSummaryStatPill(
          label = "${stringResource(R.string.team_summary_gf)}/${stringResource(R.string.team_summary_ga)}",
          value = "${summary.goalsFor}:${summary.goalsAgainst}",
          accent = tokens.brandAccent,
          subtle = tokens.brandSubtle,
          modifier = Modifier.weight(1.25f),
        )
      }
    }
  }
}

@Composable
private fun TeamSummaryStatPill(
  label: String,
  value: String,
  accent: Color,
  subtle: Color,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  Surface(
    shape = RoundedCornerShape(MalaebRadius.md),
    color = subtle,
    modifier = modifier,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall.tabularNumeric().copy(
          fontWeight = FontWeight.Bold,
        ),
        color = accent,
        maxLines = 1,
      )
      Spacer(modifier = Modifier.height(1.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = tokens.textSecondary,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun TeamSeasonMatchCardContent(
  match: MatchItem,
  teamId: String,
  isSelected: Boolean,
  isHomeFavorite: Boolean,
  isAwayFavorite: Boolean,
  onClick: () -> Unit,
) {
  val tokens = LocalMalaebColors.current
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier
        .fillMaxWidth()
        .padding(
          start = MalaebSpacing.lg,
          end = MalaebSpacing.lg,
          top = 10.dp,
        ),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.weight(1f),
      ) {
        LeagueLogoBadge(
          logoUrl = match.leagueLogoUrl,
          contentDescription = match.leagueArabicName,
          size = 16.dp,
          leagueSlug = match.leagueSlug,
        )
        Text(
          text = match.leagueArabicName,
          style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
          ),
          color = tokens.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (match.status == MatchStatus.FINISHED) {
        val homeScore = match.homeTeam.score
        val awayScore = match.awayTeam.score
        if (homeScore != null && awayScore != null) {
          val isHomeTeam = match.homeTeam.id == teamId
          val teamGoals = if (isHomeTeam) homeScore else awayScore
          val oppGoals = if (isHomeTeam) awayScore else homeScore
          val (labelRes, accentColor, subtleColor) = when {
            teamGoals > oppGoals -> Triple(R.string.team_result_win, tokens.winAccent, tokens.winSubtle)
            teamGoals < oppGoals -> Triple(R.string.team_result_loss, tokens.liveAccent, tokens.liveSubtle)
            else -> Triple(R.string.team_result_draw, tokens.drawAccent, tokens.drawSubtle)
          }
          Surface(
            shape = RoundedCornerShape(MalaebRadius.pill),
            color = subtleColor,
          ) {
            Text(
              text = stringResource(labelRes),
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
              ),
              color = accentColor,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
        }
      }
    }

    MatchRow(
      match = match,
      isSelected = isSelected,
      isHomeFavorite = isHomeFavorite,
      isAwayFavorite = isAwayFavorite,
      onClick = onClick,
    )
  }
}

@Composable
private fun TeamCompetitionsFilterStrip(
  competitions: List<TeamCompetitionOption>,
  totalCount: Int,
  selectedSlug: String?,
  onSelectCompetition: (String?) -> Unit,
) {
  val tokens = LocalMalaebColors.current
  LazyRow(
    contentPadding = PaddingValues(horizontal = MalaebSpacing.lg, vertical = MalaebSpacing.xs),
    horizontalArrangement = Arrangement.spacedBy(MalaebSpacing.xs + 2.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("team_competitions_strip"),
  ) {
    item(key = "all_competitions") {
      val selected = selectedSlug == null
      val bg by animateColorAsState(
        targetValue = if (selected) tokens.tealSubtle else tokens.surface,
        label = "team_comp_all_bg",
      )
      Surface(
        onClick = { onSelectCompetition(null) },
        shape = RoundedCornerShape(MalaebRadius.pill),
        color = bg,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("team_comp_all"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
          Text(
            text = stringResource(R.string.team_season_all_competitions),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) tokens.tealAccent else tokens.textSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          )
          if (totalCount > 0) {
            Text(
              text = totalCount.toString(),
              style = MaterialTheme.typography.labelSmall.tabularNumeric(),
              color = if (selected) tokens.tealAccent else tokens.textTertiary,
            )
          }
        }
      }
    }

    items(competitions, key = { it.slug }) { comp ->
      val selected = comp.slug == selectedSlug
      val bg by animateColorAsState(
        targetValue = if (selected) tokens.tealSubtle else tokens.surface,
        label = "team_comp_bg",
      )
      Surface(
        onClick = { onSelectCompetition(if (selected) null else comp.slug) },
        shape = RoundedCornerShape(MalaebRadius.pill),
        color = bg,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("team_comp_${comp.slug}"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
        ) {
          LeagueLogoBadge(
            logoUrl = comp.logoUrl,
            contentDescription = comp.arabicName,
            size = 16.dp,
            leagueSlug = comp.slug,
          )
          Text(
            text = comp.arabicName,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) tokens.tealAccent else tokens.textSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
          )
          Text(
            text = comp.matchCount.toString(),
            style = MaterialTheme.typography.labelSmall.tabularNumeric(),
            color = if (selected) tokens.tealAccent else tokens.textTertiary,
          )
        }
      }
    }
  }
}

@Composable
private fun TeamSeasonStatusFilterStrip(
  selectedFilter: MatchFilter,
  counts: MatchStatusCounts,
  onSelectFilter: (MatchFilter) -> Unit,
) {
  val tokens = LocalMalaebColors.current
  val items = listOf(
    Triple(MatchFilter.ALL, stringResource(R.string.filter_all), counts.all),
    Triple(MatchFilter.LIVE, stringResource(R.string.filter_live), counts.live),
    Triple(MatchFilter.UPCOMING, stringResource(R.string.filter_upcoming), counts.upcoming),
    Triple(MatchFilter.FINISHED, stringResource(R.string.filter_finished), counts.finished),
  )

  LazyRow(
    contentPadding = PaddingValues(horizontal = MalaebSpacing.lg, vertical = MalaebSpacing.xs),
    horizontalArrangement = Arrangement.spacedBy(MalaebSpacing.xs + 2.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    items(items, key = { it.first.name }) { (filter, label, count) ->
      val selected = filter == selectedFilter
      val (accentColor, subtleColor) = when (filter) {
        MatchFilter.ALL -> tokens.brandAccent to tokens.brandSubtle
        MatchFilter.LIVE -> tokens.liveAccent to tokens.liveSubtle
        MatchFilter.UPCOMING -> tokens.tealAccent to tokens.tealSubtle
        MatchFilter.FINISHED -> tokens.winAccent to tokens.winSubtle
      }
      val bg by animateColorAsState(
        targetValue = if (selected) subtleColor else tokens.surface,
        label = "team_season_filter_bg",
      )
      Surface(
        onClick = { onSelectFilter(filter) },
        shape = RoundedCornerShape(MalaebRadius.pill),
        color = bg,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("team_season_filter_${filter.name.lowercase()}"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
          if (filter == MatchFilter.LIVE && count > 0) {
            LivePulseDot(color = tokens.liveAccent, size = 5.dp)
          }
          Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) accentColor else tokens.textSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          )
          if (count > 0) {
            Text(
              text = count.toString(),
              style = MaterialTheme.typography.labelSmall.tabularNumeric(),
              color = if (selected) accentColor else tokens.textTertiary,
            )
          }
        }
      }
    }
  }
}
