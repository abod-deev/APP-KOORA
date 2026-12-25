package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.example.domain.model.AbsenceReasonType
import com.example.domain.model.AbsentPlayer
import com.example.domain.model.LineupStatus
import com.example.domain.model.MatchDetailData
import com.example.domain.model.MatchEvent
import com.example.domain.model.MatchEventType
import com.example.domain.model.MatchItem
import com.example.domain.model.MatchLineupPlayer
import com.example.domain.model.MatchShareFormatter
import com.example.domain.model.MatchStatus
import com.example.domain.model.TeamInfo
import com.example.domain.model.computeHalfTimeSummary
import com.example.domain.model.isHighlightEvent
import com.example.domain.model.isRunningLiveClock
import com.example.ui.components.AnimatedStatComparisonCard
import com.example.ui.components.LeagueLogoBadge
import com.example.ui.components.LeagueStandingsContent
import com.example.ui.components.LivePulseDot
import com.example.ui.components.MalaebEmptyState
import com.example.ui.components.MatchDetailsInfoTab
import com.example.ui.components.SingleTeamPitchFormationView
import com.example.ui.components.TeamCrest
import com.example.ui.components.rememberLiveClockDisplay
import com.example.ui.theme.LocalMalaebColors
import com.example.ui.theme.MalaebRadius
import com.example.ui.theme.MalaebSpacing
import com.example.ui.theme.tabularNumeric
import com.example.ui.viewmodel.LeagueStandingsUiState
import com.example.ui.viewmodel.MatchDetailUiState
import kotlinx.coroutines.launch

private enum class MatchDetailTab {
  EVENTS,
  DETAILS,
  STATS,
  LINEUPS,
  STANDINGS,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchDetailScreen(
  uiState: MatchDetailUiState,
  showBackButton: Boolean,
  standingsState: LeagueStandingsUiState = LeagueStandingsUiState.Loading,
  onLoadStandings: () -> Unit = {},
  onRetryStandings: () -> Unit = {},
  favoriteTeamIds: Set<String> = emptySet(),
  onToggleFavoriteTeam: (String, String?, String?) -> Unit = { _, _, _ -> },
  onTeamClick: (TeamInfo, String) -> Unit = { _, _ -> },
  onLeagueClick: (leagueSlug: String, leagueName: String, leagueLogoUrl: String?) -> Unit = { _, _, _ -> },
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (showBackButton) {
    BackHandler(onBack = onBack)
  }

  val tokens = LocalMalaebColors.current
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val favAddedMsg = stringResource(R.string.favorite_team_added)
  val favRemovedMsg = stringResource(R.string.favorite_team_removed)
  val refreshFailedMsg = stringResource(R.string.refresh_failed_snackbar)
  val shareChooserTitle = stringResource(R.string.share_match_chooser_title)

  val previewMatch = when (uiState) {
    is MatchDetailUiState.Loading -> uiState.previewMatch
    is MatchDetailUiState.Success -> uiState.data.match
    is MatchDetailUiState.Error -> uiState.previewMatch
  }
  val detailData = (uiState as? MatchDetailUiState.Success)?.data
  val refreshErrorCount = (uiState as? MatchDetailUiState.Success)?.refreshErrorCount ?: 0

  LaunchedEffect(refreshErrorCount) {
    if (refreshErrorCount > 0) {
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(
        message = refreshFailedMsg,
        duration = SnackbarDuration.Short,
      )
    }
  }

  val matchStatus = detailData?.match?.status ?: previewMatch?.status
  val hasMatchStarted = matchStatus == MatchStatus.LIVE ||
    matchStatus == MatchStatus.FINISHED ||
    matchStatus == MatchStatus.SUSPENDED ||
    matchStatus == MatchStatus.ABANDONED
  val visibleTabs = remember(hasMatchStarted) {
    if (hasMatchStarted) {
      listOf(
        MatchDetailTab.EVENTS,
        MatchDetailTab.DETAILS,
        MatchDetailTab.STATS,
        MatchDetailTab.LINEUPS,
        MatchDetailTab.STANDINGS,
      )
    } else {
      listOf(
        MatchDetailTab.DETAILS,
        MatchDetailTab.LINEUPS,
        MatchDetailTab.STANDINGS,
      )
    }
  }
  var selectedTab by remember(previewMatch?.id) {
    mutableStateOf(visibleTabs.first())
  }
  val resolvedTab = if (selectedTab in visibleTabs) selectedTab else visibleTabs.first()
  val selectedTabIndex = visibleTabs.indexOf(resolvedTab).coerceAtLeast(0)

  val density = LocalDensity.current
  val collapseThresholdPx = with(density) { 44.dp.toPx() }
  val expandThresholdPx = with(density) { 10.dp.toPx() }
  val maxAccumulatedPx = with(density) { 96.dp.toPx() }
  var accumulatedScrollPx by remember(previewMatch?.id) { mutableFloatStateOf(0f) }
  var isHeaderCollapsed by remember(previewMatch?.id) { mutableStateOf(false) }

  LaunchedEffect(resolvedTab) {
    accumulatedScrollPx = 0f
    isHeaderCollapsed = false
    if (resolvedTab == MatchDetailTab.STANDINGS) {
      onLoadStandings()
    }
  }

  val headerNestedScrollConnection = remember(collapseThresholdPx, expandThresholdPx, maxAccumulatedPx) {
    object : NestedScrollConnection {
      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        if (consumed.y < 0f) {
          accumulatedScrollPx = (accumulatedScrollPx - consumed.y).coerceIn(0f, maxAccumulatedPx)
        } else if (consumed.y > 0f || (available.y > 0f && source == NestedScrollSource.UserInput)) {
          val upDelta = consumed.y + available.y.coerceAtLeast(0f)
          accumulatedScrollPx = (accumulatedScrollPx - upDelta).coerceIn(0f, maxAccumulatedPx)
        }
        if (accumulatedScrollPx >= collapseThresholdPx) {
          isHeaderCollapsed = true
        } else if (accumulatedScrollPx <= expandThresholdPx) {
          isHeaderCollapsed = false
        }
        return Offset.Zero
      }
    }
  }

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
      if (previewMatch != null) {
        EditorialScoreboardHeader(
          match = previewMatch,
          attendance = detailData?.attendance,
          showBackButton = showBackButton,
          isCollapsed = isHeaderCollapsed,
          isHomeFavorite = previewMatch.homeTeam.id in favoriteTeamIds,
          isAwayFavorite = previewMatch.awayTeam.id in favoriteTeamIds,
          onToggleFavoriteHome = {
            val wasFav = previewMatch.homeTeam.id in favoriteTeamIds
            onToggleFavoriteTeam(
              previewMatch.homeTeam.id,
              previewMatch.homeTeam.arabicName,
              previewMatch.homeTeam.logoUrl,
            )
            scope.launch {
              snackbarHostState.currentSnackbarData?.dismiss()
              snackbarHostState.showSnackbar(
                message = String.format(if (wasFav) favRemovedMsg else favAddedMsg, previewMatch.homeTeam.arabicName),
                duration = SnackbarDuration.Short,
              )
            }
          },
          onToggleFavoriteAway = {
            val wasFav = previewMatch.awayTeam.id in favoriteTeamIds
            onToggleFavoriteTeam(
              previewMatch.awayTeam.id,
              previewMatch.awayTeam.arabicName,
              previewMatch.awayTeam.logoUrl,
            )
            scope.launch {
              snackbarHostState.currentSnackbarData?.dismiss()
              snackbarHostState.showSnackbar(
                message = String.format(if (wasFav) favRemovedMsg else favAddedMsg, previewMatch.awayTeam.arabicName),
                duration = SnackbarDuration.Short,
              )
            }
          },
          onLeagueClick = {
            onLeagueClick(
              previewMatch.leagueSlug,
              previewMatch.leagueArabicName,
              previewMatch.leagueLogoUrl,
            )
          },
          onHomeTeamClick = { onTeamClick(previewMatch.homeTeam, previewMatch.leagueSlug) },
          onAwayTeamClick = { onTeamClick(previewMatch.awayTeam, previewMatch.leagueSlug) },
          onBack = onBack,
          onShare = {
            val shareText = MatchShareFormatter.formatMatchSummary(
              match = previewMatch,
              roundLabel = detailData?.roundLabel,
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
              type = "text/plain"
              putExtra(Intent.EXTRA_TEXT, shareText)
            }
            val chooser = Intent.createChooser(sendIntent, shareChooserTitle)
            runCatching { context.startActivity(chooser) }
          },
          onRefresh = onRefresh,
        )
      }

      when (uiState) {
        is MatchDetailUiState.Loading -> {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .testTag("detail_loading"),
          ) {
            CircularProgressIndicator(
              color = tokens.brandAccent,
              strokeWidth = 2.5.dp,
            )
          }
        }

        is MatchDetailUiState.Error -> {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .padding(MalaebSpacing.xl),
          ) {
            Text(
              text = stringResource(R.string.error_loading_title),
              style = MaterialTheme.typography.titleMedium,
              color = tokens.textPrimary,
            )
            Spacer(modifier = Modifier.height(MalaebSpacing.md))
            Button(onClick = onRefresh) {
              Text(text = stringResource(R.string.retry))
            }
          }
        }

        is MatchDetailUiState.Success -> {
          val tabsContent: @Composable () -> Unit = {
            visibleTabs.forEachIndexed { index, tab ->
              val title = when (tab) {
                MatchDetailTab.EVENTS -> stringResource(R.string.tab_events)
                MatchDetailTab.DETAILS -> stringResource(R.string.tab_details)
                MatchDetailTab.STATS -> stringResource(R.string.tab_stats)
                MatchDetailTab.LINEUPS -> stringResource(R.string.tab_lineups)
                MatchDetailTab.STANDINGS -> stringResource(R.string.tab_match_standings)
              }
              Tab(
                selected = resolvedTab == tab,
                onClick = { selectedTab = tab },
                text = {
                  Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (resolvedTab == tab) tokens.textPrimary else tokens.textSecondary,
                    fontWeight = if (resolvedTab == tab) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                modifier = Modifier.testTag("detail_tab_$index"),
              )
            }
          }

          if (visibleTabs.size > 3) {
            SecondaryScrollableTabRow(
              selectedTabIndex = selectedTabIndex,
              edgePadding = 8.dp,
              containerColor = tokens.canvas,
              contentColor = tokens.brandAccent,
              indicator = {
                TabRowDefaults.SecondaryIndicator(
                  modifier = Modifier.tabIndicatorOffset(selectedTabIndex),
                  height = 2.dp,
                  color = tokens.brandAccent,
                )
              },
              divider = {
                HorizontalDivider(thickness = 0.5.dp, color = tokens.divider)
              },
              tabs = tabsContent,
            )
          } else {
            SecondaryTabRow(
              selectedTabIndex = selectedTabIndex,
              containerColor = tokens.canvas,
              contentColor = tokens.brandAccent,
              indicator = {
                TabRowDefaults.SecondaryIndicator(
                  modifier = Modifier.tabIndicatorOffset(selectedTabIndex),
                  height = 2.dp,
                  color = tokens.brandAccent,
                )
              },
              divider = {
                HorizontalDivider(thickness = 0.5.dp, color = tokens.divider)
              },
              tabs = tabsContent,
            )
          }

          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .nestedScroll(headerNestedScrollConnection),
          ) {
            AnimatedContent(
              targetState = resolvedTab,
              transitionSpec = {
                fadeIn(animationSpec = tween(160)) togetherWith fadeOut(animationSpec = tween(120))
              },
              label = "match_detail_tab_content",
              modifier = Modifier.fillMaxSize(),
            ) { currentTab ->
              when (currentTab) {
                MatchDetailTab.EVENTS -> EventsTimelineTab(
                  events = uiState.data.events,
                  homeName = uiState.data.match.homeTeam.arabicName,
                  awayName = uiState.data.match.awayTeam.arabicName,
                  homeScore = uiState.data.match.homeTeam.score,
                  awayScore = uiState.data.match.awayTeam.score,
                  matchStatus = uiState.data.match.status,
                  minuteDisplay = uiState.data.match.minuteDisplay,
                )
                MatchDetailTab.DETAILS -> MatchDetailsInfoTab(
                  data = uiState.data,
                  onLeagueClick = onLeagueClick,
                  onTeamClick = { teamId, teamName, teamLogoUrl, leagueSlug ->
                    onTeamClick(
                      TeamInfo(
                        id = teamId,
                        name = teamName,
                        arabicName = teamName,
                        abbreviation = teamName.take(3),
                        logoUrl = teamLogoUrl,
                        score = null,
                        isWinner = false,
                        record = null,
                      ),
                      leagueSlug,
                    )
                  },
                )
                MatchDetailTab.STATS -> StatsComparisonTab(data = uiState.data)
                MatchDetailTab.LINEUPS -> LineupsSectionTab(data = uiState.data)
                MatchDetailTab.STANDINGS -> LeagueStandingsContent(
                  standingsUiState = standingsState,
                  favoriteTeamIds = favoriteTeamIds,
                  leagueSlug = uiState.data.match.leagueSlug,
                  onRetry = onRetryStandings,
                  highlightHomeTeam = uiState.data.match.homeTeam,
                  highlightAwayTeam = uiState.data.match.awayTeam,
                  listTestTag = "match_detail_standings_list",
                  onTeamClick = { teamId, teamName, teamLogoUrl, leagueSlug ->
                    onTeamClick(
                      TeamInfo(
                        id = teamId,
                        name = teamName,
                        arabicName = teamName,
                        abbreviation = teamName.take(3),
                        logoUrl = teamLogoUrl,
                        score = null,
                        isWinner = false,
                        record = null,
                      ),
                      leagueSlug,
                    )
                  },
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun EditorialScoreboardHeader(
  match: MatchItem,
  attendance: String?,
  showBackButton: Boolean,
  isCollapsed: Boolean,
  isHomeFavorite: Boolean,
  isAwayFavorite: Boolean,
  onToggleFavoriteHome: () -> Unit,
  onToggleFavoriteAway: () -> Unit,
  onLeagueClick: () -> Unit,
  onHomeTeamClick: () -> Unit,
  onAwayTeamClick: () -> Unit,
  onBack: () -> Unit,
  onShare: () -> Unit,
  onRefresh: () -> Unit,
) {
  val tokens = LocalMalaebColors.current
  val glowColor = when (match.status) {
    MatchStatus.LIVE -> tokens.liveAccent
    MatchStatus.FINISHED -> tokens.winAccent
    MatchStatus.UPCOMING -> tokens.tealAccent
    MatchStatus.POSTPONED,
    MatchStatus.SUSPENDED -> tokens.upcomingAccent
    MatchStatus.CANCELED,
    MatchStatus.ABANDONED -> tokens.liveAccent
    MatchStatus.UNKNOWN -> tokens.textTertiary
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(tokens.canvas)
      .drawBehind {
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              glowColor.copy(alpha = if (tokens.isDark) 0.16f else 0.08f),
              Color.Transparent,
            ),
            center = Offset(size.width * 0.5f, size.height * 0.35f),
            radius = size.width * 0.7f,
          ),
        )
      }
      .statusBarsPadding(),
  ) {
    AnimatedContent(
      targetState = isCollapsed,
      transitionSpec = {
        (fadeIn(tween(180)) + expandVertically(tween(200))) togetherWith
          (fadeOut(tween(140)) + shrinkVertically(tween(180)))
      },
      label = "scoreboard_header_collapse",
    ) { collapsed ->
      if (collapsed) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MalaebSpacing.xs, vertical = 4.dp)
            .testTag("collapsed_scoreboard_header"),
        ) {
          if (showBackButton) {
            IconButton(
              onClick = onBack,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("detail_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = tokens.textPrimary,
                modifier = Modifier.size(20.dp),
              )
            }
          } else {
            Spacer(modifier = Modifier.width(MalaebSpacing.sm))
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.End,
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(MalaebRadius.sm))
                .clickable(
                  role = Role.Button,
                  onClickLabel = stringResource(R.string.cd_open_team_season, match.homeTeam.arabicName),
                  onClick = onHomeTeamClick,
                )
                .padding(horizontal = 4.dp, vertical = 6.dp),
            ) {
              Text(
                text = match.homeTeam.arabicName,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f, fill = false),
              )
              Spacer(modifier = Modifier.width(6.dp))
              TeamCrest(
                logoUrl = match.homeTeam.logoUrl,
                fallbackCode = match.homeTeam.abbreviation,
                contentDescription = match.homeTeam.arabicName,
                teamId = match.homeTeam.id,
                size = 22.dp,
              )
            }

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.padding(horizontal = 8.dp),
            ) {
              if (match.status == MatchStatus.UPCOMING ||
                match.status == MatchStatus.POSTPONED ||
                match.status == MatchStatus.CANCELED ||
                ((match.status == MatchStatus.SUSPENDED ||
                  match.status == MatchStatus.ABANDONED ||
                  match.status == MatchStatus.UNKNOWN) &&
                  (match.homeTeam.score == null || match.awayTeam.score == null))
              ) {
                val centerText = when (match.status) {
                  MatchStatus.POSTPONED -> stringResource(R.string.status_postponed)
                  MatchStatus.CANCELED -> stringResource(R.string.status_canceled)
                  MatchStatus.ABANDONED -> stringResource(R.string.status_abandoned)
                  MatchStatus.SUSPENDED -> stringResource(R.string.status_suspended)
                  MatchStatus.UNKNOWN -> stringResource(R.string.status_unknown)
                  else -> match.kickoffTimeFormatted
                }
                val centerColor = when (match.status) {
                  MatchStatus.CANCELED,
                  MatchStatus.ABANDONED -> tokens.liveAccent
                  MatchStatus.UNKNOWN -> tokens.textSecondary
                  else -> tokens.upcomingAccent
                }
                Text(
                  text = centerText,
                  style = MaterialTheme.typography.labelMedium.tabularNumeric().copy(
                    fontWeight = FontWeight.Bold,
                  ),
                  color = centerColor,
                )
              } else {
                Text(
                  text = "${match.homeTeam.score ?: 0} - ${match.awayTeam.score ?: 0}",
                  style = MaterialTheme.typography.titleMedium.tabularNumeric().copy(
                    fontWeight = FontWeight.Bold,
                  ),
                  color = tokens.textPrimary,
                )
                val collapsedClockText = if (match.status == MatchStatus.LIVE) {
                  rememberLiveClockDisplay(match)
                } else {
                  match.minuteDisplay
                }
                val isCollapsedNumeric = match.status == MatchStatus.LIVE && isRunningLiveClock(collapsedClockText)
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  if (match.status == MatchStatus.LIVE) {
                    LivePulseDot(color = tokens.liveAccent, size = 4.dp)
                  }
                  CompositionLocalProvider(
                    LocalLayoutDirection provides if (isCollapsedNumeric) LayoutDirection.Ltr else LocalLayoutDirection.current,
                  ) {
                    Text(
                      text = collapsedClockText,
                      style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                      ),
                      color = if (match.status == MatchStatus.LIVE) tokens.liveAccent else tokens.textSecondary,
                      maxLines = 1,
                    )
                  }
                }
              }
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Start,
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(MalaebRadius.sm))
                .clickable(
                  role = Role.Button,
                  onClickLabel = stringResource(R.string.cd_open_team_season, match.awayTeam.arabicName),
                  onClick = onAwayTeamClick,
                )
                .padding(horizontal = 4.dp, vertical = 6.dp),
            ) {
              TeamCrest(
                logoUrl = match.awayTeam.logoUrl,
                fallbackCode = match.awayTeam.abbreviation,
                contentDescription = match.awayTeam.arabicName,
                teamId = match.awayTeam.id,
                size = 22.dp,
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = match.awayTeam.arabicName,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
              )
            }
          }

          IconButton(
            onClick = onRefresh,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("detail_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Refresh,
              contentDescription = stringResource(R.string.cd_refresh),
              tint = tokens.textPrimary,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      } else {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MalaebSpacing.xs, vertical = 2.dp),
        ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      if (showBackButton) {
        IconButton(
          onClick = onBack,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("detail_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.cd_back),
            tint = tokens.textPrimary,
            modifier = Modifier.size(20.dp),
          )
        }
      } else {
        Spacer(modifier = Modifier.width(MalaebSpacing.md))
      }

      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.weight(1f),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
          modifier = Modifier
            .clip(RoundedCornerShape(MalaebRadius.pill))
            .clickable(
              role = Role.Button,
              onClickLabel = stringResource(R.string.cd_open_league_from_match, match.leagueArabicName),
              onClick = onLeagueClick,
            )
            .minimumInteractiveComponentSize()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("detail_league_header_pill"),
        ) {
          LeagueLogoBadge(
            logoUrl = match.leagueLogoUrl,
            contentDescription = match.leagueArabicName,
            size = 18.dp,
            leagueSlug = match.leagueSlug,
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = match.leagueArabicName,
            style = MaterialTheme.typography.labelLarge,
            color = tokens.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      IconButton(
        onClick = onShare,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("detail_share_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Share,
          contentDescription = stringResource(R.string.cd_share_match),
          tint = tokens.textSecondary,
          modifier = Modifier.size(19.dp),
        )
      }

      IconButton(
        onClick = onRefresh,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("detail_refresh_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Refresh,
          contentDescription = stringResource(R.string.cd_refresh),
          tint = tokens.textPrimary,
          modifier = Modifier.size(20.dp),
        )
      }
    }

    // Symmetrical True-RTL Compact Scoreboard with Favorite Team Stars
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = MalaebSpacing.sm),
    ) {
      ScoreboardTeamColumn(
        name = match.homeTeam.arabicName,
        logoUrl = match.homeTeam.logoUrl,
        abbreviation = match.homeTeam.abbreviation,
        teamId = match.homeTeam.id,
        isFavorite = isHomeFavorite,
        onTeamClick = onHomeTeamClick,
        onToggleFavorite = onToggleFavoriteHome,
        crestTestTag = "scoreboard_home_team_crest",
        testTag = "favorite_home_team",
        modifier = Modifier.weight(1f),
      )

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = MalaebSpacing.xs),
      ) {
        if (match.status == MatchStatus.UPCOMING ||
          match.status == MatchStatus.POSTPONED ||
          match.status == MatchStatus.CANCELED ||
          ((match.status == MatchStatus.SUSPENDED ||
            match.status == MatchStatus.ABANDONED ||
            match.status == MatchStatus.UNKNOWN) &&
            (match.homeTeam.score == null || match.awayTeam.score == null))
        ) {
          if (match.status == MatchStatus.POSTPONED ||
            match.status == MatchStatus.CANCELED ||
            match.status == MatchStatus.ABANDONED ||
            match.status == MatchStatus.SUSPENDED ||
            match.status == MatchStatus.UNKNOWN
          ) {
            val statusTextRes = when (match.status) {
              MatchStatus.CANCELED -> R.string.status_canceled
              MatchStatus.ABANDONED -> R.string.status_abandoned
              MatchStatus.SUSPENDED -> R.string.status_suspended
              MatchStatus.UNKNOWN -> R.string.status_unknown
              else -> R.string.status_postponed
            }
            val statusColor = when (match.status) {
              MatchStatus.CANCELED,
              MatchStatus.ABANDONED -> tokens.liveAccent
              MatchStatus.UNKNOWN -> tokens.textSecondary
              else -> tokens.upcomingAccent
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
              Text(
                text = "--:--",
                style = MaterialTheme.typography.headlineSmall.tabularNumeric().copy(
                  fontWeight = FontWeight.Bold,
                ),
                color = tokens.textPrimary,
              )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = stringResource(statusTextRes),
              style = MaterialTheme.typography.labelSmall,
              color = statusColor,
            )
          } else {
            val timeParts = match.kickoffTimeFormatted.trim().split(" ", limit = 2)
            val timeDigits = timeParts.firstOrNull().orEmpty().ifBlank { "--:--" }
            val periodLabel = timeParts.getOrNull(1).orEmpty()
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
              Text(
                text = timeDigits,
                style = MaterialTheme.typography.headlineSmall.tabularNumeric().copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 22.sp,
                ),
                color = tokens.textPrimary,
              )
            }
            if (periodLabel.isNotBlank()) {
              Text(
                text = periodLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.SemiBold,
                ),
                color = tokens.upcomingAccent,
              )
            }
          }
        } else {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = (match.homeTeam.score ?: 0).toString(),
              style = MaterialTheme.typography.headlineSmall.tabularNumeric().copy(
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
              ),
              color = tokens.textPrimary,
            )
            Text(
              text = "-",
              style = MaterialTheme.typography.titleLarge.tabularNumeric(),
              color = tokens.textTertiary,
            )
            Text(
              text = (match.awayTeam.score ?: 0).toString(),
              style = MaterialTheme.typography.headlineSmall.tabularNumeric().copy(
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
              ),
              color = tokens.textPrimary,
            )
          }
          Spacer(modifier = Modifier.height(4.dp))
          val isLive = match.status == MatchStatus.LIVE
          val expandedClockText = if (isLive) rememberLiveClockDisplay(match) else match.minuteDisplay
          val isExpandedNumeric = isLive && isRunningLiveClock(expandedClockText)
          Surface(
            shape = RoundedCornerShape(MalaebRadius.pill),
            color = if (isLive) tokens.liveSubtle else tokens.surfaceElevated,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
              if (isLive) {
                LivePulseDot(color = tokens.liveAccent, size = 5.dp)
              }
              CompositionLocalProvider(
                LocalLayoutDirection provides if (isExpandedNumeric) LayoutDirection.Ltr else LocalLayoutDirection.current,
              ) {
                Text(
                  text = expandedClockText,
                  style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                  ),
                  color = if (isLive) tokens.liveAccent else tokens.textSecondary,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }

      ScoreboardTeamColumn(
        name = match.awayTeam.arabicName,
        logoUrl = match.awayTeam.logoUrl,
        abbreviation = match.awayTeam.abbreviation,
        teamId = match.awayTeam.id,
        isFavorite = isAwayFavorite,
        onTeamClick = onAwayTeamClick,
        onToggleFavorite = onToggleFavoriteAway,
        crestTestTag = "scoreboard_away_team_crest",
        testTag = "favorite_away_team",
        modifier = Modifier.weight(1f),
      )
    }

    if (!match.venueName.isNullOrBlank() || !attendance.isNullOrBlank()) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 4.dp),
      ) {
        if (!match.venueName.isNullOrBlank()) {
          Icon(
            imageVector = Icons.Outlined.LocationOn,
            contentDescription = null,
            tint = tokens.textTertiary,
            modifier = Modifier.size(11.dp),
          )
          Spacer(modifier = Modifier.width(3.dp))
          Text(
            text = listOfNotNull(match.venueName, match.venueCity)
              .map { it.trim() }
              .filter { it.isNotBlank() }
              .distinct()
              .joinToString("، "),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = tokens.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (!attendance.isNullOrBlank()) {
          Spacer(modifier = Modifier.width(MalaebSpacing.sm))
          Icon(
            imageVector = Icons.Outlined.Groups,
            contentDescription = null,
            tint = tokens.textTertiary,
            modifier = Modifier.size(11.dp),
          )
          Spacer(modifier = Modifier.width(3.dp))
          Text(
            text = attendance,
            style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(fontSize = 10.5.sp),
            color = tokens.textTertiary,
          )
        }
      }
    } else {
      Spacer(modifier = Modifier.height(4.dp))
    }
        }
      }
    }
  }
}

@Composable
private fun ScoreboardTeamColumn(
  name: String,
  logoUrl: String?,
  abbreviation: String,
  teamId: String,
  isFavorite: Boolean,
  onTeamClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  crestTestTag: String,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .clip(RoundedCornerShape(MalaebRadius.md))
        .clickable(
          role = Role.Button,
          onClickLabel = stringResource(R.string.cd_open_team_season, name),
          onClick = onTeamClick,
        )
        .minimumInteractiveComponentSize()
        .padding(horizontal = 8.dp, vertical = 4.dp)
        .testTag(crestTestTag),
    ) {
      TeamCrest(
        logoUrl = logoUrl,
        fallbackCode = abbreviation,
        contentDescription = stringResource(R.string.cd_open_team_season, name),
        teamId = teamId,
        size = 40.dp,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = name,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
        color = tokens.textPrimary,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
    IconButton(
      onClick = onToggleFavorite,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .testTag(testTag),
    ) {
      Icon(
        imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
        contentDescription = stringResource(
          if (isFavorite) R.string.cd_unfavorite_team else R.string.cd_favorite_team,
        ),
        tint = if (isFavorite) tokens.goldAccent else tokens.textTertiary,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@Composable
private fun EventsTimelineTab(
  events: List<MatchEvent>,
  homeName: String,
  awayName: String,
  homeScore: Int?,
  awayScore: Int?,
  matchStatus: MatchStatus,
  minuteDisplay: String,
) {
  val tokens = LocalMalaebColors.current
  if (events.isEmpty()) {
    MalaebEmptyState(
      icon = Icons.Outlined.SportsSoccer,
      title = stringResource(R.string.tab_events),
      description = stringResource(R.string.no_events_yet),
    )
    return
  }

  val isMatchFinished = matchStatus == MatchStatus.FINISHED
  var showHighlightsOnly by remember { mutableStateOf(true) }

  val displayedEvents = remember(events, isMatchFinished, showHighlightsOnly) {
    if (isMatchFinished && showHighlightsOnly) {
      events.filter { it.type.isHighlightEvent() }
    } else {
      events
    }
  }

  val htSummary = remember(displayedEvents, matchStatus, minuteDisplay) {
    computeHalfTimeSummary(
      events = displayedEvents,
      status = matchStatus,
      minuteDisplay = minuteDisplay,
    )
  }

  LazyColumn(
    contentPadding = PaddingValues(MalaebSpacing.md),
    verticalArrangement = Arrangement.spacedBy(MalaebSpacing.sm),
    modifier = Modifier
      .fillMaxSize()
      .testTag("events_list"),
  ) {
    if (isMatchFinished) {
      item(key = "events_filter_pills") {
        Surface(
          shape = RoundedCornerShape(MalaebRadius.pill),
          color = tokens.surface,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(3.dp),
          ) {
            listOf(
              true to stringResource(R.string.events_highlights_tab),
              false to stringResource(R.string.events_all_tab),
            ).forEach { (isHighlightsTab, label) ->
              val selected = showHighlightsOnly == isHighlightsTab
              val bg by animateColorAsState(
                targetValue = if (selected) tokens.brandSubtle else Color.Transparent,
                label = "events_filter_bg",
              )
              Surface(
                onClick = { showHighlightsOnly = isHighlightsTab },
                shape = RoundedCornerShape(MalaebRadius.pill),
                color = bg,
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag(if (isHighlightsTab) "events_filter_highlights" else "events_filter_all"),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) tokens.brandAccent else tokens.textSecondary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }

    item(key = "events_timeline_card") {
      Surface(
        shape = RoundedCornerShape(MalaebRadius.lg),
        color = tokens.surface,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = MalaebSpacing.md, vertical = 8.dp),
          ) {
            Text(
              text = homeName,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = tokens.brandAccent,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = awayName,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = tokens.awayAccent,
              textAlign = TextAlign.End,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
          }
          HorizontalDivider(thickness = 0.75.dp, color = tokens.divider)

          if (isMatchFinished) {
            FullTimeSeparatorRow(
              homeScore = homeScore ?: 0,
              awayScore = awayScore ?: 0,
            )
          }

          if (displayedEvents.isEmpty()) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxWidth()
                .padding(MalaebSpacing.lg),
            ) {
              Text(
                text = stringResource(R.string.events_highlights_empty),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
                textAlign = TextAlign.Center,
              )
            }
          } else {
            val renderEventList: @Composable (List<MatchEvent>) -> Unit = { list ->
              list.forEachIndexed { index, event ->
                TwoSidedEventRow(event = event)
                if (index < list.lastIndex) {
                  HorizontalDivider(
                    thickness = 0.5.dp,
                    color = tokens.divider,
                    modifier = Modifier.padding(horizontal = MalaebSpacing.md),
                  )
                }
              }
            }

            renderEventList(htSummary.secondHalfEvents)

            if (htSummary.showDivider) {
              HalfTimeSeparatorRow(
                homeFirstHalfGoals = htSummary.homeFirstHalfGoals,
                awayFirstHalfGoals = htSummary.awayFirstHalfGoals,
              )
            }

            renderEventList(htSummary.firstHalfEvents)
          }
        }
      }
    }
  }
}

@Composable
private fun FullTimeSeparatorRow(
  homeScore: Int,
  awayScore: Int,
) {
  val tokens = LocalMalaebColors.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = MalaebSpacing.md, vertical = 10.dp)
      .testTag("fulltime_divider"),
  ) {
    HorizontalDivider(
      thickness = 0.75.dp,
      color = tokens.divider,
      modifier = Modifier.weight(1f),
    )
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(horizontal = 10.dp),
    ) {
      Text(
        text = stringResource(R.string.fulltime_divider_label),
        style = MaterialTheme.typography.labelSmall.copy(
          fontWeight = FontWeight.SemiBold,
          fontSize = 10.5.sp,
        ),
        color = tokens.textSecondary,
      )
      Text(
        text = "•",
        style = MaterialTheme.typography.labelSmall,
        color = tokens.textTertiary,
      )
      Text(
        text = "$homeScore - $awayScore",
        style = MaterialTheme.typography.labelMedium.tabularNumeric().copy(
          fontWeight = FontWeight.Bold,
        ),
        color = tokens.textPrimary,
      )
    }
    HorizontalDivider(
      thickness = 0.75.dp,
      color = tokens.divider,
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun HalfTimeSeparatorRow(
  homeFirstHalfGoals: Int,
  awayFirstHalfGoals: Int,
) {
  val tokens = LocalMalaebColors.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = MalaebSpacing.md, vertical = 10.dp)
      .testTag("halftime_divider"),
  ) {
    HorizontalDivider(
      thickness = 0.75.dp,
      color = tokens.tealAccent.copy(alpha = 0.45f),
      modifier = Modifier.weight(1f),
    )
    Surface(
      shape = RoundedCornerShape(MalaebRadius.pill),
      color = tokens.tealSubtle,
      border = BorderStroke(0.5.dp, tokens.tealAccent.copy(alpha = 0.35f)),
      modifier = Modifier.padding(horizontal = 10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
      ) {
        Text(
          text = stringResource(R.string.halftime_divider_label),
          style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
          ),
          color = tokens.tealAccent,
        )
        Text(
          text = "•",
          style = MaterialTheme.typography.labelSmall,
          color = tokens.tealAccent.copy(alpha = 0.7f),
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Text(
            text = homeFirstHalfGoals.toString(),
            style = MaterialTheme.typography.labelMedium.tabularNumeric().copy(
              fontWeight = FontWeight.Bold,
            ),
            color = tokens.textPrimary,
          )
          Text(
            text = "-",
            style = MaterialTheme.typography.labelSmall.tabularNumeric(),
            color = tokens.textSecondary,
          )
          Text(
            text = awayFirstHalfGoals.toString(),
            style = MaterialTheme.typography.labelMedium.tabularNumeric().copy(
              fontWeight = FontWeight.Bold,
            ),
            color = tokens.textPrimary,
          )
        }
      }
    }
    HorizontalDivider(
      thickness = 0.75.dp,
      color = tokens.tealAccent.copy(alpha = 0.45f),
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun TwoSidedEventRow(event: MatchEvent) {
  val tokens = LocalMalaebColors.current
  val primaryName = event.playerName.ifBlank { eventLabel(event.type) }
  val secondary = event.secondaryPlayerName
  val subtitle = if (!secondary.isNullOrBlank()) {
    "${eventLabel(event.type)} • $secondary"
  } else {
    eventLabel(event.type)
  }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = MalaebSpacing.sm, vertical = 7.dp),
  ) {
    // Home Team Side (Right in RTL)
    Box(modifier = Modifier.weight(1f)) {
      if (event.isHomeTeam) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Start,
          modifier = Modifier.fillMaxWidth(),
        ) {
          EventTypeIndicator(type = event.type)
          Spacer(modifier = Modifier.width(6.dp))
          Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(
              text = primaryName,
              style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
              ),
              color = tokens.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = subtitle,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
              color = tokens.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    // Center Minute Badge
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.width(46.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(MalaebRadius.pill),
        color = tokens.surfaceElevated,
      ) {
        Text(
          text = event.clock.ifBlank { "-" },
          style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
          ),
          color = if (event.isHomeTeam) tokens.brandAccent else tokens.awayAccent,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }

    // Away Team Side (Left in RTL)
    Box(modifier = Modifier.weight(1f)) {
      if (!event.isHomeTeam) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.End,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.weight(1f, fill = false),
          ) {
            Text(
              text = primaryName,
              style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
              ),
              color = tokens.textPrimary,
              textAlign = TextAlign.End,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = subtitle,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
              color = tokens.textSecondary,
              textAlign = TextAlign.End,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(modifier = Modifier.width(6.dp))
          EventTypeIndicator(type = event.type)
        }
      }
    }
  }
}

@Composable
private fun EventTypeIndicator(type: MatchEventType) {
  val tokens = LocalMalaebColors.current
  when (type) {
    MatchEventType.GOAL,
    MatchEventType.PENALTY_GOAL,
    MatchEventType.OWN_GOAL,
    -> {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(22.dp)
          .clip(CircleShape)
          .background(if (type == MatchEventType.OWN_GOAL) tokens.liveSubtle else tokens.winSubtle),
      ) {
        Icon(
          imageVector = Icons.Outlined.SportsSoccer,
          contentDescription = null,
          tint = if (type == MatchEventType.OWN_GOAL) tokens.liveAccent else tokens.winAccent,
          modifier = Modifier.size(13.dp),
        )
      }
    }

    MatchEventType.MISSED_PENALTY -> {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(22.dp)
          .clip(CircleShape)
          .background(tokens.liveSubtle),
      ) {
        Icon(
          imageVector = Icons.Outlined.Close,
          contentDescription = null,
          tint = tokens.liveAccent,
          modifier = Modifier.size(13.dp),
        )
      }
    }

    MatchEventType.YELLOW_CARD -> {
      Box(
        modifier = Modifier
          .padding(horizontal = 4.dp)
          .size(width = 11.dp, height = 15.dp)
          .clip(RoundedCornerShape(2.5.dp))
          .background(tokens.drawAccent),
      )
    }

    MatchEventType.RED_CARD -> {
      Box(
        modifier = Modifier
          .padding(horizontal = 4.dp)
          .size(width = 11.dp, height = 15.dp)
          .clip(RoundedCornerShape(2.5.dp))
          .background(tokens.liveAccent),
      )
    }

    MatchEventType.SUBSTITUTION -> {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(22.dp)
          .clip(CircleShape)
          .background(tokens.tealSubtle),
      ) {
        Icon(
          imageVector = Icons.Outlined.SwapHoriz,
          contentDescription = null,
          tint = tokens.tealAccent,
          modifier = Modifier.size(13.dp),
        )
      }
    }
  }
}

@Composable
private fun eventLabel(type: MatchEventType): String = when (type) {
  MatchEventType.GOAL -> stringResource(R.string.goal_label)
  MatchEventType.PENALTY_GOAL -> stringResource(R.string.penalty_goal_label)
  MatchEventType.MISSED_PENALTY -> stringResource(R.string.missed_penalty_label)
  MatchEventType.OWN_GOAL -> stringResource(R.string.own_goal_label)
  MatchEventType.YELLOW_CARD -> stringResource(R.string.yellow_card_label)
  MatchEventType.RED_CARD -> stringResource(R.string.red_card_label)
  MatchEventType.SUBSTITUTION -> stringResource(R.string.sub_label)
}

@Composable
private fun StatsComparisonTab(data: MatchDetailData) {
  if (data.stats.isEmpty()) {
    MalaebEmptyState(
      icon = Icons.Outlined.SportsSoccer,
      title = stringResource(R.string.tab_stats),
      description = stringResource(R.string.no_stats_yet),
    )
    return
  }

  val homeName = data.match.homeTeam.arabicName
  val awayName = data.match.awayTeam.arabicName

  LazyColumn(
    contentPadding = PaddingValues(MalaebSpacing.md),
    verticalArrangement = Arrangement.spacedBy(MalaebSpacing.sm),
    modifier = Modifier
      .fillMaxSize()
      .testTag("stats_list"),
  ) {
    item(key = "stats_bars") {
      AnimatedStatComparisonCard(
        stats = data.stats,
        homeName = homeName,
        awayName = awayName,
      )
    }
  }
}

@Composable
private fun LineupsSectionTab(data: MatchDetailData) {
  val tokens = LocalMalaebColors.current
  val hasAnyData = data.homeLineup.isNotEmpty() ||
    data.awayLineup.isNotEmpty() ||
    data.homeAbsent.isNotEmpty() ||
    data.awayAbsent.isNotEmpty()

  if (!hasAnyData) {
    MalaebEmptyState(
      icon = Icons.Outlined.Groups,
      title = stringResource(R.string.tab_lineups),
      description = stringResource(R.string.no_lineups_yet),
    )
    return
  }

  var selectedTeamIndex by remember(data.match.id) { mutableIntStateOf(0) }
  val isHomeSelected = selectedTeamIndex == 0
  val selectedTeam = if (isHomeSelected) data.match.homeTeam else data.match.awayTeam
  val selectedLineup = if (isHomeSelected) data.homeLineup else data.awayLineup
  val selectedFormation = if (isHomeSelected) data.formationHome else data.formationAway
  val selectedAbsent = if (isHomeSelected) data.homeAbsent else data.awayAbsent
  val teamAccent = if (isHomeSelected) tokens.brandAccent else tokens.awayAccent

  val starters = remember(selectedLineup) { selectedLineup.filter { it.isStarter } }
  val subs = remember(selectedLineup) { selectedLineup.filter { !it.isStarter } }

  LazyColumn(
    contentPadding = PaddingValues(MalaebSpacing.md),
    verticalArrangement = Arrangement.spacedBy(MalaebSpacing.sm),
    modifier = Modifier
      .fillMaxSize()
      .testTag("lineups_list"),
  ) {
    item(key = "lineup_team_toggle") {
      Surface(
        shape = RoundedCornerShape(MalaebRadius.pill),
        color = tokens.surface,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(3.dp),
        ) {
          listOf(
            Triple(0, data.match.homeTeam, tokens.brandAccent),
            Triple(1, data.match.awayTeam, tokens.awayAccent),
          ).forEach { (teamIdx, team, accent) ->
            val selected = selectedTeamIndex == teamIdx
            val activeBg = if (teamIdx == 0) tokens.brandSubtle else tokens.awayAccent.copy(alpha = 0.16f)
            val bg by animateColorAsState(
              targetValue = if (selected) activeBg else Color.Transparent,
              label = "lineup_team_toggle_bg",
            )
            Surface(
              onClick = { selectedTeamIndex = teamIdx },
              shape = RoundedCornerShape(MalaebRadius.pill),
              color = bg,
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag(if (teamIdx == 0) "lineup_home_team_tab" else "lineup_away_team_tab"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
              ) {
                TeamCrest(
                  logoUrl = team.logoUrl,
                  fallbackCode = team.abbreviation,
                  contentDescription = team.arabicName,
                  teamId = team.id,
                  size = 16.dp,
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = stringResource(R.string.lineup_team_format, team.arabicName),
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selected) accent else tokens.textSecondary,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }

    if (data.lineupStatus == LineupStatus.PROBABLE &&
      (data.homeLineup.isNotEmpty() || data.awayLineup.isNotEmpty())
    ) {
      item(key = "lineup_status_banner") {
        LineupStatusBanner()
      }
    }

    if (starters.isNotEmpty()) {
      item(key = "pitch_view_${selectedTeam.id}") {
        SingleTeamPitchFormationView(
          formation = selectedFormation,
          starters = starters,
          accentColor = teamAccent,
        )
      }
    } else if (selectedLineup.isEmpty()) {
      item(key = "team_lineup_empty_${selectedTeam.id}") {
        Surface(
          shape = RoundedCornerShape(MalaebRadius.lg),
          color = tokens.surface,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
              .fillMaxWidth()
              .padding(MalaebSpacing.lg),
          ) {
            Icon(
              imageVector = Icons.Outlined.Groups,
              contentDescription = null,
              tint = tokens.textTertiary,
              modifier = Modifier.size(26.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = stringResource(R.string.no_team_lineup_yet, selectedTeam.arabicName),
              style = MaterialTheme.typography.bodySmall,
              color = tokens.textSecondary,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }

    if (subs.isNotEmpty()) {
      item(key = "subs_list_${selectedTeam.id}") {
        SingleTeamSubstitutesCard(
          title = "${stringResource(R.string.substitutes_label)} (${subs.size})",
          players = subs,
          accentColor = teamAccent,
        )
      }
    }

    item(key = "absent_players_${selectedTeam.id}") {
      AbsentPlayersCard(absentPlayers = selectedAbsent)
    }
  }
}

@Composable
private fun LineupStatusBanner() {
  val tokens = LocalMalaebColors.current
  val accent = tokens.upcomingAccent
  val subtle = tokens.upcomingSubtle

  Surface(
    shape = RoundedCornerShape(MalaebRadius.md),
    color = subtle,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("lineup_status_badge"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = MalaebSpacing.md, vertical = 9.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.Schedule,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(16.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.lineup_status_probable),
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = accent,
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
          text = stringResource(R.string.lineup_probable_hint),
          style = MaterialTheme.typography.labelSmall,
          color = tokens.textSecondary,
        )
      }
    }
  }
}

@Composable
private fun SingleTeamSubstitutesCard(
  title: String,
  players: List<MatchLineupPlayer>,
  accentColor: Color,
) {
  val tokens = LocalMalaebColors.current
  Surface(
    shape = RoundedCornerShape(MalaebRadius.lg),
    color = tokens.surface,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("substitutes_card"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = tokens.textSecondary,
        modifier = Modifier.padding(horizontal = MalaebSpacing.md, vertical = 10.dp),
      )
      HorizontalDivider(thickness = 0.75.dp, color = tokens.divider)

      players.forEachIndexed { idx, player ->
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MalaebSpacing.md, vertical = 7.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(24.dp)
              .clip(CircleShape)
              .background(accentColor.copy(alpha = 0.14f)),
          ) {
            Text(
              text = player.jersey,
              style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(
                fontWeight = FontWeight.Bold,
              ),
              color = accentColor,
            )
          }
          Spacer(modifier = Modifier.width(MalaebSpacing.sm))
          Text(
            text = player.name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = tokens.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
        }
        if (idx < players.lastIndex) {
          HorizontalDivider(
            thickness = 0.5.dp,
            color = tokens.divider,
            modifier = Modifier.padding(horizontal = MalaebSpacing.md),
          )
        }
      }
    }
  }
}

@Composable
private fun AbsentPlayersCard(
  absentPlayers: List<AbsentPlayer>,
) {
  val tokens = LocalMalaebColors.current
  Surface(
    shape = RoundedCornerShape(MalaebRadius.lg),
    color = tokens.surface,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("absent_players_card"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = MalaebSpacing.md, vertical = 10.dp),
      ) {
        Text(
          text = stringResource(R.string.absent_players_title),
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = tokens.textSecondary,
        )
        if (absentPlayers.isNotEmpty()) {
          Surface(
            shape = RoundedCornerShape(MalaebRadius.pill),
            color = tokens.liveSubtle,
          ) {
            Text(
              text = absentPlayers.size.toString(),
              style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
              ),
              color = tokens.liveAccent,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
            )
          }
        }
      }
      HorizontalDivider(thickness = 0.75.dp, color = tokens.divider)

      if (absentPlayers.isEmpty()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MalaebSpacing.md, vertical = 10.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.PersonOff,
            contentDescription = null,
            tint = tokens.textTertiary,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.no_absent_players),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textTertiary,
          )
        }
      } else {
        absentPlayers.forEachIndexed { idx, player ->
          val (badgeColor, badgeBg) = when (player.reasonType) {
            AbsenceReasonType.RED_CARD -> tokens.liveAccent to tokens.liveSubtle
            AbsenceReasonType.INJURY -> tokens.liveAccent to tokens.liveSubtle
            AbsenceReasonType.SUSPENSION -> tokens.upcomingAccent to tokens.upcomingAccent.copy(alpha = 0.14f)
            AbsenceReasonType.OTHER -> tokens.textSecondary to tokens.surfaceElevated
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = MalaebSpacing.md, vertical = 8.dp),
          ) {
            when (player.reasonType) {
              AbsenceReasonType.RED_CARD -> {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.size(24.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .size(width = 11.dp, height = 15.dp)
                      .clip(RoundedCornerShape(2.5.dp))
                      .background(tokens.liveAccent),
                  )
                }
              }
              AbsenceReasonType.INJURY -> {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Healing,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(13.dp),
                  )
                }
              }
              AbsenceReasonType.SUSPENSION -> {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Block,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(13.dp),
                  )
                }
              }
              AbsenceReasonType.OTHER -> {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.PersonOff,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(13.dp),
                  )
                }
              }
            }

            Spacer(modifier = Modifier.width(MalaebSpacing.sm))

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = player.name,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val meta = listOfNotNull(
                player.jersey.takeIf { it.isNotBlank() && it != "-" }?.let { "#$it" },
                player.position.takeIf { it.isNotBlank() },
              ).joinToString(" • ")
              if (meta.isNotBlank()) {
                Text(
                  text = meta,
                  style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(fontSize = 10.sp),
                  color = tokens.textTertiary,
                )
              }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Surface(
              shape = RoundedCornerShape(MalaebRadius.pill),
              color = badgeBg,
            ) {
              Text(
                text = player.reasonLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 10.sp,
                ),
                color = badgeColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }
          if (idx < absentPlayers.lastIndex) {
            HorizontalDivider(
              thickness = 0.5.dp,
              color = tokens.divider,
              modifier = Modifier.padding(horizontal = MalaebSpacing.md),
            )
          }
        }
      }
    }
  }
}

@Composable
fun EmptyMatchSelectionPane(modifier: Modifier = Modifier) {
  val tokens = LocalMalaebColors.current
  MalaebEmptyState(
    icon = Icons.Outlined.SportsSoccer,
    title = stringResource(R.string.match_details_title),
    description = stringResource(R.string.select_match_prompt),
    modifier = modifier.background(tokens.canvas),
  )
}
