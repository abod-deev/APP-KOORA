package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.R
import com.example.domain.model.MatchFilter
import com.example.domain.model.MatchItem
import com.example.domain.model.MatchStatusCounts
import com.example.ui.components.LeagueLogoBadge
import com.example.ui.components.LeagueStandingsContent
import com.example.ui.components.LivePulseDot
import com.example.ui.components.MalaebEmptyState
import com.example.ui.components.MalaebErrorState
import com.example.ui.components.MalaebSkeletonFeed
import com.example.ui.components.MatchRow
import com.example.ui.theme.LocalMalaebColors
import com.example.ui.theme.MalaebRadius
import com.example.ui.theme.MalaebSpacing
import com.example.ui.theme.tabularNumeric
import com.example.ui.viewmodel.LeagueMatchesScreenState
import com.example.ui.viewmodel.LeagueMatchesUiState
import com.example.ui.viewmodel.LeagueSection
import com.example.ui.viewmodel.LeagueStandingsUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeagueMatchesScreen(
  state: LeagueMatchesScreenState,
  selectedMatchId: String? = null,
  favoriteTeamIds: Set<String> = emptySet(),
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onSelectSection: (LeagueSection) -> Unit = {},
  onRetryStandings: () -> Unit = onRefresh,
  onSelectFilter: (MatchFilter) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onMatchClick: (MatchItem) -> Unit,
  onTeamClick: (teamId: String, teamName: String, teamLogoUrl: String?, leagueSlug: String) -> Unit = { _, _, _, _ -> },
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val tokens = LocalMalaebColors.current
  val focusManager = LocalFocusManager.current
  val success = state.uiState as? LeagueMatchesUiState.Success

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
            .padding(horizontal = MalaebSpacing.xs, vertical = MalaebSpacing.xs),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("league_season_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
              tint = tokens.textPrimary,
              modifier = Modifier.size(20.dp),
            )
          }

          LeagueLogoBadge(
            logoUrl = state.leagueLogoUrl,
            contentDescription = state.leagueName,
            size = 26.dp,
            leagueSlug = state.leagueSlug,
          )
          Spacer(modifier = Modifier.width(MalaebSpacing.sm))

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = state.leagueName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = tokens.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val subtitle = if (state.selectedSection == LeagueSection.STANDINGS) {
              val standingSeason = (state.standingsUiState as? LeagueStandingsUiState.Success)
                ?.data?.seasonDisplayName
              standingSeason ?: stringResource(R.string.tab_standings)
            } else if (success != null) {
              stringResource(R.string.league_season_matches_count, success.counts.all)
            } else {
              stringResource(R.string.league_season_subtitle)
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
            onClick = onRefresh,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("league_season_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Refresh,
              contentDescription = stringResource(R.string.cd_refresh),
              tint = tokens.textPrimary,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        // Section Switcher: Matches | Standings
        LeagueSectionSwitcher(
          selectedSection = state.selectedSection,
          onSelectSection = onSelectSection,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MalaebSpacing.lg)
            .padding(bottom = MalaebSpacing.sm),
        )

        if (state.selectedSection == LeagueSection.MATCHES) {
          // Inline Team Search inside Season Fixtures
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
                  text = stringResource(R.string.league_season_search_hint),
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
                .testTag("league_season_search_input"),
            )
          }

          // Multi-Color Status Filter Strip
          LeagueSeasonFilterStrip(
            selectedFilter = state.selectedFilter,
            counts = success?.counts ?: MatchStatusCounts(),
            onSelectFilter = onSelectFilter,
          )
        }

        HorizontalDivider(thickness = 0.5.dp, color = tokens.divider)
      }

      PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
      ) {
        when (state.selectedSection) {
          LeagueSection.MATCHES -> {
            when (val ui = state.uiState) {
              is LeagueMatchesUiState.Loading -> {
                MalaebSkeletonFeed(includeFeaturedSkeleton = false)
              }

              is LeagueMatchesUiState.Error -> {
                MalaebErrorState(onRetry = onRefresh)
              }

              is LeagueMatchesUiState.Success -> {
                if (ui.dayGroups.isEmpty()) {
                  MalaebEmptyState(
                    icon = Icons.Outlined.SportsSoccer,
                    title = stringResource(R.string.empty_matches_title),
                    description = if (state.searchQuery.isNotBlank()) {
                      stringResource(R.string.empty_search_desc)
                    } else {
                      stringResource(R.string.league_season_empty_desc)
                    },
                    primaryActionLabel = if (state.searchQuery.isNotBlank() || state.selectedFilter != MatchFilter.ALL) {
                      stringResource(R.string.show_all_matches)
                    } else {
                      null
                    },
                    onPrimaryAction = {
                      onSearchQueryChange("")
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
                      .testTag("league_season_matches_list"),
                  ) {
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
                              MatchRow(
                                match = match,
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

          LeagueSection.STANDINGS -> {
            LeagueStandingsContent(
              standingsUiState = state.standingsUiState,
              favoriteTeamIds = favoriteTeamIds,
              leagueSlug = state.leagueSlug,
              onRetry = onRetryStandings,
              onTeamClick = onTeamClick,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LeagueSectionSwitcher(
  selectedSection: LeagueSection,
  onSelectSection: (LeagueSection) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  val sections = listOf(
    LeagueSection.MATCHES to R.string.tab_matches,
    LeagueSection.STANDINGS to R.string.tab_standings,
  )

  Surface(
    shape = RoundedCornerShape(MalaebRadius.pill),
    color = tokens.surfaceElevated,
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(3.dp),
    ) {
      sections.forEach { (section, labelRes) ->
        val selected = section == selectedSection
        val bg by animateColorAsState(
          targetValue = if (selected) tokens.brandSubtle else Color.Transparent,
          label = "league_section_bg",
        )
        Surface(
          onClick = { onSelectSection(section) },
          shape = RoundedCornerShape(MalaebRadius.pill),
          color = bg,
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .testTag(
              if (section == LeagueSection.MATCHES) "league_section_matches" else "league_section_standings",
            ),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Text(
              text = stringResource(labelRes),
              style = MaterialTheme.typography.labelMedium,
              color = if (selected) tokens.brandAccent else tokens.textSecondary,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LeagueSeasonFilterStrip(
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
        label = "season_filter_bg",
      )
      Surface(
        onClick = { onSelectFilter(filter) },
        shape = RoundedCornerShape(MalaebRadius.pill),
        color = bg,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("season_filter_${filter.name.lowercase()}"),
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

