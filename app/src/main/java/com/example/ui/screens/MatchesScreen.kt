package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.MatchDay
import com.example.domain.model.MatchFilter
import com.example.domain.model.MatchItem
import com.example.domain.model.MatchStatusCounts
import com.example.domain.model.ThemePreference
import com.example.ui.components.CompetitionContainer
import com.example.ui.components.ExpandableInstantSearchBar
import com.example.ui.components.LivePulseDot
import com.example.ui.components.MalaebEmptyState
import com.example.ui.components.MalaebErrorState
import com.example.ui.components.MalaebImageLoader
import com.example.ui.components.MalaebSkeletonFeed
import com.example.ui.components.ThemeIconButton
import com.example.ui.components.UnifiedFilterStrip
import com.example.ui.theme.LocalMalaebColors
import com.example.ui.theme.MalaebRadius
import com.example.ui.theme.MalaebSpacing
import com.example.ui.theme.tabularNumeric
import com.example.ui.viewmodel.MatchesScreenState
import com.example.ui.viewmodel.MatchesUiState
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val DAY_PAGER_TOTAL = 7301
private const val DAY_PAGER_CENTER = 3650

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchesScreen(
  state: MatchesScreenState,
  onSelectDate: (MatchDay) -> Unit,
  onSelectFilter: (MatchFilter) -> Unit,
  onToggleOnlyFavorites: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onRefresh: () -> Unit,
  onCycleTheme: () -> Unit,
  onSetLeagueVisible: (String, Boolean) -> Unit,
  onShowAllLeagues: () -> Unit,
  onOpenLeaguesTab: () -> Unit,
  onOpenLive: () -> Unit = {},
  onLeagueClick: (leagueSlug: String, leagueName: String, leagueLogoUrl: String?) -> Unit,
  onMatchClick: (MatchItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var showDatePicker by remember { mutableStateOf(false) }
  var isSearchOpen by rememberSaveable { mutableStateOf(state.searchQuery.isNotEmpty()) }

  val today = MatchDay.today()
  val anchorDay = remember { today }

  val totalMatchesForDay = (state.uiState as? MatchesUiState.Success)?.totalMatchesForDay ?: 0
  LaunchedEffect(state.selectedDate, totalMatchesForDay) {
    val success = state.uiState as? MatchesUiState.Success ?: return@LaunchedEffect
    if (success.leagueGroups.isEmpty()) return@LaunchedEffect
    val toPrefetch = success.leagueGroups.flatMap { it.matches }
      .distinctBy { it.id }
    MalaebImageLoader.prefetchMatchesLogos(context = context, matches = toPrefetch, maxMatches = 24)
  }
  val initialPage = remember(anchorDay) {
    (DAY_PAGER_CENTER + anchorDay.daysUntil(state.selectedDate)).coerceIn(0, DAY_PAGER_TOTAL - 1)
  }
  val pagerState = rememberPagerState(
    initialPage = initialPage,
    pageCount = { DAY_PAGER_TOTAL },
  )

  var programmaticTargetPage by remember { mutableStateOf<Int?>(null) }
  val currentSelectedDate by rememberUpdatedState(state.selectedDate)
  val currentOnSelectDate by rememberUpdatedState(onSelectDate)

  LaunchedEffect(state.selectedDate) {
    val targetPage = (DAY_PAGER_CENTER + anchorDay.daysUntil(state.selectedDate))
      .coerceIn(0, DAY_PAGER_TOTAL - 1)
    if (pagerState.currentPage != targetPage) {
      programmaticTargetPage = targetPage
      if (abs(targetPage - pagerState.currentPage) <= 3) {
        pagerState.animateScrollToPage(targetPage)
      } else {
        pagerState.scrollToPage(targetPage)
      }
      programmaticTargetPage = null
    }
  }

  LaunchedEffect(pagerState) {
    snapshotFlow { pagerState.settledPage }
      .collect { settled ->
        if (programmaticTargetPage != null && settled != programmaticTargetPage) {
          return@collect
        }
        val targetDay = anchorDay.plusDays(settled - DAY_PAGER_CENTER)
        if (targetDay != currentSelectedDate) {
          currentOnSelectDate(targetDay)
        }
      }
  }

  val hiddenMessageTemplate = stringResource(R.string.league_hidden_snackbar)
  val undoLabel = stringResource(R.string.undo_action)

  if (showDatePicker) {
    val pickerState = rememberDatePickerState(
      initialSelectedDateMillis = state.selectedDate.toUtcMillis(),
    )
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            pickerState.selectedDateMillis?.let { millis ->
              onSelectDate(MatchDay.fromUtcMillis(millis))
            }
            showDatePicker = false
          },
        ) {
          Text(text = stringResource(R.string.done_action))
        }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) {
          Text(text = stringResource(R.string.cancel_action))
        }
      },
    ) {
      DatePicker(state = pickerState)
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
        .padding(innerPadding),
    ) {
      // Minimalist Top Header directly on Canvas with Live button
      MatchesMinimalHeader(
        selectedDate = state.selectedDate,
        liveCount = state.liveTodayCount,
        isSearchOpen = isSearchOpen,
        themePreference = state.themePreference,
        onOpenLive = onOpenLive,
        onToggleSearch = {
          val next = !isSearchOpen
          isSearchOpen = next
          if (!next && state.searchQuery.isNotEmpty()) {
            onSearchQueryChange("")
          }
        },
        onOpenCalendar = { showDatePicker = true },
        onCycleTheme = onCycleTheme,
        onJumpToday = { onSelectDate(MatchDay.today()) },
      )

      // Expandable Pill Search (only consumes space when user opens search)
      ExpandableInstantSearchBar(
        visible = isSearchOpen,
        query = state.searchQuery,
        suggestions = state.quickSearchSuggestions,
        onQueryChange = onSearchQueryChange,
      )

      // Single Unified Status + Favorites Pill Strip
      val success = state.uiState as? MatchesUiState.Success
      val counts = success?.counts ?: MatchStatusCounts()
      val favoritesCount = success?.favoritesMatchCount ?: 0
      UnifiedFilterStrip(
        selectedFilter = state.selectedFilter,
        counts = counts,
        onlyFavorites = state.onlyFavorites,
        favoritesCount = favoritesCount,
        onSelectFilter = onSelectFilter,
        onToggleOnlyFavorites = onToggleOnlyFavorites,
      )

      // Subtle inline note when leagues are hidden
      AnimatedVisibility(visible = state.hiddenLeaguesCount > 0) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MalaebSpacing.lg)
            .padding(bottom = MalaebSpacing.xs)
            .testTag("hidden_leagues_banner"),
        ) {
          Icon(
            imageVector = Icons.Outlined.VisibilityOff,
            contentDescription = null,
            tint = tokens.textTertiary,
            modifier = Modifier.size(13.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.hidden_leagues_banner, state.hiddenLeaguesCount),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.textSecondary,
            modifier = Modifier.weight(1f),
          )
          TextButton(
            onClick = onOpenLeaguesTab,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            modifier = Modifier.height(30.dp),
          ) {
            Text(
              text = stringResource(R.string.edit_leagues),
              style = MaterialTheme.typography.labelMedium,
              color = tokens.brandAccent,
            )
          }
          TextButton(
            onClick = onShowAllLeagues,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            modifier = Modifier.height(30.dp),
          ) {
            Text(
              text = stringResource(R.string.leagues_show_all),
              style = MaterialTheme.typography.labelMedium,
              color = tokens.textSecondary,
            )
          }
        }
      }

      // Horizontal Swipe Navigation Between Previous / Next Days
      HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .testTag("day_horizontal_pager"),
      ) { page ->
        val pageDay = anchorDay.plusDays(page - DAY_PAGER_CENTER)

        if (pageDay != state.selectedDate) {
          Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
              .fillMaxSize()
              .padding(top = MalaebSpacing.lg),
          ) {
            Surface(
              shape = RoundedCornerShape(MalaebRadius.pill),
              color = tokens.surface,
            ) {
              Text(
                text = pageDay.fullArabicHeader(today),
                style = MaterialTheme.typography.labelMedium,
                color = tokens.textSecondary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
              )
            }
          }
        } else {
          PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
          ) {
            when (val ui = state.uiState) {
              is MatchesUiState.Loading -> {
                MalaebSkeletonFeed()
              }

              is MatchesUiState.Error -> {
                MalaebErrorState(onRetry = onRefresh)
              }

              is MatchesUiState.Success -> {
                if (ui.leagueGroups.isEmpty()) {
                  val allHidden = ui.totalMatchesForDay > 0 && ui.visibleMatchesForDay == 0
                  val desc = when {
                    allHidden -> stringResource(R.string.all_leagues_hidden_desc)
                    state.onlyFavorites -> stringResource(R.string.favorites_empty_desc)
                    state.searchQuery.isNotBlank() -> stringResource(R.string.empty_search_desc)
                    state.selectedFilter == MatchFilter.LIVE -> stringResource(R.string.empty_matches_live_desc)
                    state.selectedFilter == MatchFilter.UPCOMING -> stringResource(R.string.empty_matches_upcoming_desc)
                    state.selectedFilter == MatchFilter.FINISHED -> stringResource(R.string.empty_matches_finished_desc)
                    else -> stringResource(R.string.empty_matches_all_desc)
                  }

                  val primaryLabel = when {
                    allHidden -> stringResource(R.string.leagues_show_all)
                    state.onlyFavorites || state.searchQuery.isNotBlank() || state.selectedFilter != MatchFilter.ALL ->
                      stringResource(R.string.show_all_matches)
                    state.selectedDate != MatchDay.today() -> stringResource(R.string.jump_to_today)
                    else -> null
                  }

                  val onPrimary: (() -> Unit)? = when {
                    allHidden -> onShowAllLeagues
                    state.onlyFavorites -> onToggleOnlyFavorites
                    state.searchQuery.isNotBlank() -> {
                      { onSearchQueryChange("") }
                    }
                    state.selectedFilter != MatchFilter.ALL -> {
                      { onSelectFilter(MatchFilter.ALL) }
                    }
                    state.selectedDate != MatchDay.today() -> {
                      { onSelectDate(MatchDay.today()) }
                    }
                    else -> null
                  }

                  MalaebEmptyState(
                    icon = if (state.onlyFavorites) Icons.Outlined.StarOutline else Icons.Outlined.SportsSoccer,
                    title = stringResource(R.string.empty_matches_title),
                    description = desc,
                    primaryActionLabel = primaryLabel,
                    onPrimaryAction = onPrimary,
                    secondaryActionLabel = if (allHidden) stringResource(R.string.manage_leagues_title) else null,
                    onSecondaryAction = if (allHidden) onOpenLeaguesTab else null,
                  )
                } else {
                  LazyColumn(
                    contentPadding = PaddingValues(top = MalaebSpacing.xs, bottom = MalaebSpacing.xl),
                    verticalArrangement = Arrangement.spacedBy(MalaebSpacing.lg),
                    modifier = Modifier
                      .fillMaxSize()
                      .testTag("matches_lazy_column"),
                  ) {
                    items(
                      items = ui.leagueGroups,
                      key = { it.leagueSlug },
                    ) { group ->
                      CompetitionContainer(
                        group = group,
                        selectedMatchId = state.selectedMatch?.id,
                        favoriteTeamIds = state.favoriteTeamIds,
                        onHideLeague = {
                          onSetLeagueVisible(group.leagueSlug, false)
                          scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                              message = String.format(hiddenMessageTemplate, group.leagueArabicName),
                              actionLabel = undoLabel,
                              duration = SnackbarDuration.Short,
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                              onSetLeagueVisible(group.leagueSlug, true)
                            }
                          }
                        },
                        onLeagueClick = {
                          onLeagueClick(group.leagueSlug, group.leagueArabicName, group.leagueLogoUrl)
                        },
                        onMatchClick = onMatchClick,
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

@Composable
private fun MatchesMinimalHeader(
  selectedDate: MatchDay,
  liveCount: Int,
  isSearchOpen: Boolean,
  themePreference: ThemePreference,
  onOpenLive: () -> Unit,
  onToggleSearch: () -> Unit,
  onOpenCalendar: () -> Unit,
  onCycleTheme: () -> Unit,
  onJumpToday: () -> Unit,
) {
  val tokens = LocalMalaebColors.current
  val today = MatchDay.today()

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .background(tokens.canvas)
      .statusBarsPadding()
      .padding(start = MalaebSpacing.lg, end = MalaebSpacing.xs, top = MalaebSpacing.xs),
  ) {
    Column(
      modifier = Modifier
        .weight(1f)
        .clickable(onClick = onOpenCalendar),
    ) {
      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineMedium,
        color = tokens.textPrimary,
      )
      AnimatedContent(
        targetState = selectedDate.fullArabicHeader(today),
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "header_date_label",
      ) { headerDate ->
        Text(
          text = headerDate,
          style = MaterialTheme.typography.bodySmall,
          color = tokens.textSecondary,
        )
      }
    }

    if (selectedDate != today) {
      Surface(
        onClick = onJumpToday,
        shape = RoundedCornerShape(MalaebRadius.pill),
        color = tokens.brandSubtle,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("jump_today_button"),
      ) {
        Text(
          text = stringResource(R.string.date_today),
          style = MaterialTheme.typography.labelMedium,
          color = tokens.brandAccent,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
      }
    }

    // Live Matches button moved from bottom bar to top header
    Surface(
      onClick = onOpenLive,
      shape = RoundedCornerShape(MalaebRadius.pill),
      color = if (liveCount > 0) tokens.liveSubtle else tokens.surface,
      modifier = Modifier
        .padding(end = 2.dp)
        .minimumInteractiveComponentSize()
        .testTag("header_live_button"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      ) {
        if (liveCount > 0) {
          LivePulseDot(color = tokens.liveAccent, size = 6.dp)
        }
        Text(
          text = stringResource(R.string.nav_live),
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = if (liveCount > 0) tokens.liveAccent else tokens.textSecondary,
          maxLines = 1,
          softWrap = false,
        )
        if (liveCount > 0) {
          Text(
            text = liveCount.toString(),
            style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(
              fontWeight = FontWeight.Bold,
            ),
            color = tokens.liveAccent,
          )
        }
      }
    }

    IconButton(
      onClick = onToggleSearch,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .testTag("toggle_search_button"),
    ) {
      Icon(
        imageVector = if (isSearchOpen) Icons.Outlined.Close else Icons.Outlined.Search,
        contentDescription = stringResource(R.string.cd_search),
        tint = if (isSearchOpen) tokens.brandAccent else tokens.textPrimary,
        modifier = Modifier.size(21.dp),
      )
    }

    IconButton(
      onClick = onOpenCalendar,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .testTag("calendar_picker_button"),
    ) {
      Icon(
        imageVector = Icons.Outlined.CalendarMonth,
        contentDescription = stringResource(R.string.cd_calendar),
        tint = tokens.textSecondary,
        modifier = Modifier.size(21.dp),
      )
    }

    ThemeIconButton(
      themePreference = themePreference,
      onClick = onCycleTheme,
    )
  }
}
