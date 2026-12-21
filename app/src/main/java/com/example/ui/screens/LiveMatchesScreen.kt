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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.MatchItem
import com.example.ui.components.CompetitionContainer
import com.example.ui.components.LivePulseDot
import com.example.ui.components.MalaebEmptyState
import com.example.ui.components.MalaebErrorState
import com.example.ui.components.MalaebSkeletonFeed
import com.example.ui.components.ThemeIconButton
import com.example.ui.theme.LocalMalaebColors
import com.example.ui.theme.MalaebRadius
import com.example.ui.theme.MalaebSpacing
import com.example.ui.theme.tabularNumeric
import com.example.ui.viewmodel.MatchesScreenState
import com.example.ui.viewmodel.MatchesUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveMatchesScreen(
  state: MatchesScreenState,
  onRefresh: () -> Unit,
  onCycleTheme: () -> Unit,
  onHideLeague: (String) -> Unit,
  onGoToSchedule: () -> Unit,
  onLeagueClick: (leagueSlug: String, leagueName: String, leagueLogoUrl: String?) -> Unit,
  onMatchClick: (MatchItem) -> Unit,
  onBack: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val tokens = LocalMalaebColors.current
  val liveGroups = state.liveTodayGroups
  val liveCount = state.liveTodayCount
  var onlyFavorites by remember { mutableStateOf(false) }

  val filteredLiveGroups = remember(liveGroups, onlyFavorites, state.favoriteTeamIds) {
    if (!onlyFavorites) {
      liveGroups
    } else {
      liveGroups.mapNotNull { group ->
        val favMatches = group.matches.filter {
          it.homeTeam.id in state.favoriteTeamIds || it.awayTeam.id in state.favoriteTeamIds
        }
        if (favMatches.isEmpty()) null else group.copy(matches = favMatches)
      }
    }
  }
  val hasAnyFavoriteRefs = state.favoriteTeamIds.isNotEmpty()

  Scaffold(
    containerColor = tokens.canvas,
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
            .padding(
              start = MalaebSpacing.xs,
              end = MalaebSpacing.xs,
              top = MalaebSpacing.xs,
              bottom = MalaebSpacing.sm,
            ),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("live_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
              tint = tokens.textPrimary,
              modifier = Modifier.size(20.dp),
            )
          }

          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = stringResource(R.string.nav_live),
                style = MaterialTheme.typography.headlineMedium,
                color = tokens.textPrimary,
              )
              if (liveCount > 0) {
                Spacer(modifier = Modifier.width(MalaebSpacing.sm))
                LivePulseDot(color = tokens.liveAccent, size = 7.dp)
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = stringResource(R.string.live_now_count, liveCount),
                  style = MaterialTheme.typography.labelMedium,
                  color = tokens.liveAccent,
                )
              }
            }
            Text(
              text = stringResource(R.string.live_auto_refresh_note),
              style = MaterialTheme.typography.bodySmall,
              color = tokens.textSecondary,
            )
          }

          if (hasAnyFavoriteRefs && liveCount > 0) {
            val pillBg by animateColorAsState(
              targetValue = if (onlyFavorites) tokens.goldSubtle else tokens.surface,
              label = "live_fav_bg",
            )
            Surface(
              onClick = { onlyFavorites = !onlyFavorites },
              shape = RoundedCornerShape(MalaebRadius.pill),
              color = pillBg,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("live_favorites_filter_chip"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              ) {
                Icon(
                  imageVector = if (onlyFavorites) Icons.Filled.Star else Icons.Outlined.StarOutline,
                  contentDescription = stringResource(R.string.favorites_filter_label),
                  tint = if (onlyFavorites) tokens.goldAccent else tokens.textSecondary,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = stringResource(R.string.favorites_filter_label),
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = if (onlyFavorites) FontWeight.Bold else FontWeight.Medium,
                  color = if (onlyFavorites) tokens.goldAccent else tokens.textSecondary,
                )
              }
            }
          }

          IconButton(
            onClick = onRefresh,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("live_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Refresh,
              contentDescription = stringResource(R.string.cd_refresh),
              tint = tokens.textPrimary,
              modifier = Modifier.size(21.dp),
            )
          }

          ThemeIconButton(
            themePreference = state.themePreference,
            onClick = onCycleTheme,
          )
        }
        HorizontalDivider(thickness = 0.5.dp, color = tokens.divider)
      }

      PullToRefreshBox(
        isRefreshing = state.isRefreshingLive,
        onRefresh = onRefresh,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
      ) {
        when (val liveUi = state.liveTodayUiState) {
          is MatchesUiState.Loading -> {
            MalaebSkeletonFeed(includeFeaturedSkeleton = false)
          }

          is MatchesUiState.Error -> {
            MalaebErrorState(onRetry = onRefresh)
          }

          is MatchesUiState.Success -> {
            if (filteredLiveGroups.isEmpty()) {
              if (onlyFavorites && liveGroups.isNotEmpty()) {
                MalaebEmptyState(
                  icon = Icons.Outlined.StarOutline,
                  title = stringResource(R.string.favorites_filter_label),
                  description = stringResource(R.string.live_favorites_empty_desc),
                  primaryActionLabel = stringResource(R.string.live_show_all_button),
                  onPrimaryAction = { onlyFavorites = false },
                )
              } else {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  modifier = Modifier.fillMaxSize(),
                ) {
                  val upcoming = liveUi.counts.upcoming
                  val finished = liveUi.counts.finished
                  if (upcoming > 0 || finished > 0) {
                    Spacer(modifier = Modifier.height(MalaebSpacing.lg))
                    Surface(
                      shape = RoundedCornerShape(MalaebRadius.pill),
                      color = tokens.surface,
                    ) {
                      Text(
                        text = stringResource(R.string.live_today_summary_chip, upcoming, finished),
                        style = MaterialTheme.typography.labelMedium.tabularNumeric(),
                        color = tokens.tealAccent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                      )
                    }
                  }
                  MalaebEmptyState(
                    icon = Icons.Outlined.LiveTv,
                    title = stringResource(R.string.empty_matches_title),
                    description = stringResource(R.string.empty_matches_live_desc),
                    primaryActionLabel = stringResource(R.string.go_to_today_schedule),
                    onPrimaryAction = onGoToSchedule,
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            } else {
              LazyColumn(
                contentPadding = PaddingValues(vertical = MalaebSpacing.md),
                verticalArrangement = Arrangement.spacedBy(MalaebSpacing.lg),
                modifier = Modifier
                  .fillMaxSize()
                  .testTag("live_matches_list"),
              ) {
                items(
                  items = filteredLiveGroups,
                  key = { it.leagueSlug },
                ) { group ->
                  CompetitionContainer(
                    group = group,
                    selectedMatchId = state.selectedMatch?.id,
                    favoriteTeamIds = state.favoriteTeamIds,
                    onHideLeague = { onHideLeague(group.leagueSlug) },
                    onLeagueClick = {
                      onLeagueClick(group.leagueSlug, group.leagueArabicName, group.leagueLogoUrl)
                    },
                    onMatchClick = onMatchClick,
                    showMenuActions = false,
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
