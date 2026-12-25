package com.example.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.MilitaryTech
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.ConnectivityObserver
import com.example.data.repository.FootballRepository
import com.example.domain.model.MatchDay
import com.example.domain.model.ThemePreference
import com.example.ui.screens.CompetitionScreen
import com.example.ui.screens.EmptyMatchSelectionPane
import com.example.ui.screens.LeagueMatchesScreen
import com.example.ui.screens.LeaguesScreen
import com.example.ui.screens.LiveMatchesScreen
import com.example.ui.screens.MatchDetailScreen
import com.example.ui.screens.MatchesScreen
import com.example.ui.screens.OfflineGateScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SplashTransitionPolicy
import com.example.ui.screens.TeamMatchesScreen
import com.example.ui.theme.LocalMalaebColors
import com.example.ui.theme.MalaebRadius
import com.example.ui.theme.MalaebTheme
import com.example.ui.viewmodel.LeagueMatchesViewModel
import com.example.ui.viewmodel.MatchDetailViewModel
import com.example.ui.viewmodel.MatchesUiState
import com.example.ui.viewmodel.MatchesViewModel
import com.example.ui.viewmodel.TeamMatchesViewModel
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

@Serializable
data object MatchesTabRoute

@Serializable
data object CompetitionTabRoute

@Serializable
data object LeaguesTabRoute

@Serializable
data object LiveMatchesRoute

@Serializable
data class MatchDetailRoute(
  val leagueSlug: String,
  val eventId: String,
)

@Serializable
data class LeagueMatchesRoute(
  val leagueSlug: String,
  val leagueName: String,
  val leagueLogoUrl: String? = null,
)

@Serializable
data class TeamMatchesRoute(
  val teamId: String,
  val teamName: String,
  val teamLogoUrl: String? = null,
  val leagueSlug: String,
)

private enum class TopDestination(
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val tag: String,
) {
  MATCHES(
    labelRes = R.string.nav_matches,
    selectedIcon = Icons.Filled.SportsSoccer,
    unselectedIcon = Icons.Outlined.SportsSoccer,
    tag = "nav_matches",
  ),
  COMPETITION(
    labelRes = R.string.nav_competition,
    selectedIcon = Icons.Filled.MilitaryTech,
    unselectedIcon = Icons.Outlined.MilitaryTech,
    tag = "nav_competition",
  ),
  LEAGUES(
    labelRes = R.string.nav_leagues,
    selectedIcon = Icons.Filled.EmojiEvents,
    unselectedIcon = Icons.Outlined.EmojiEvents,
    tag = "nav_leagues",
  ),
}

@Composable
fun MalaebApp(
  repository: FootballRepository,
  preferencesRepository: UserPreferencesRepository,
  connectivityObserver: ConnectivityObserver? = null,
) {
  val matchesViewModel: MatchesViewModel = viewModel(
    factory = MatchesViewModel.Factory(
      repository = repository,
      preferencesRepository = preferencesRepository,
      connectivityObserver = connectivityObserver,
    ),
  )
  val appLifecycleOwner = LocalLifecycleOwner.current
  var isAppStarted by remember {
    mutableStateOf(appLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
  }
  var needsHomeLivePolling by remember { mutableStateOf(true) }
  DisposableEffect(appLifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> isAppStarted = true
        Lifecycle.Event.ON_STOP -> isAppStarted = false
        else -> Unit
      }
    }
    isAppStarted = appLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
    appLifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      appLifecycleOwner.lifecycle.removeObserver(observer)
    }
  }
  LaunchedEffect(matchesViewModel, isAppStarted, needsHomeLivePolling) {
    matchesViewModel.setForegroundActive(isAppStarted && needsHomeLivePolling)
  }
  val screenState by matchesViewModel.screenState.collectAsStateWithLifecycle()
  var showSplash by rememberSaveable { mutableStateOf(true) }
  val latestLoadSettled = rememberUpdatedState(
    screenState.requiresOnlineConnection || screenState.uiState !is MatchesUiState.Loading,
  )

  LaunchedEffect(showSplash) {
    if (!showSplash) return@LaunchedEffect
    val startMillis = System.currentTimeMillis()
    while (showSplash) {
      val elapsed = System.currentTimeMillis() - startMillis
      if (SplashTransitionPolicy.shouldDismissSplash(elapsed, latestLoadSettled.value)) {
        showSplash = false
        break
      }
      delay(60L)
    }
  }

  val systemDark = isSystemInDarkTheme()
  val isDarkTheme = when (screenState.themePreference) {
    ThemePreference.SYSTEM -> systemDark
    ThemePreference.DARK -> true
    ThemePreference.LIGHT -> false
  }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      val controller = WindowCompat.getInsetsController(window, view)
      val useLightSystemBars = !showSplash && !isDarkTheme
      controller.isAppearanceLightStatusBars = useLightSystemBars
      controller.isAppearanceLightNavigationBars = useLightSystemBars
    }
  }

  MalaebTheme(darkTheme = isDarkTheme) {
    val tokens = LocalMalaebColors.current

    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .background(tokens.canvas),
    ) {
      val isExpandedLayout = maxWidth >= 840.dp

      if (screenState.requiresOnlineConnection) {
        OfflineGateScreen(
          isChecking = screenState.isCheckingConnection,
          onRetry = matchesViewModel::retryOnlineConnection,
        )
      } else if (isExpandedLayout) {
        var activeTab by remember { mutableStateOf(TopDestination.MATCHES) }
        var showLivePane by remember { mutableStateOf(false) }
        var activeLeagueSelection by remember { mutableStateOf<LeagueMatchesRoute?>(null) }
        var activeTeamSelection by remember { mutableStateOf<TeamMatchesRoute?>(null) }
        val expandedNeedsHomePolling = activeLeagueSelection == null &&
          (showLivePane || activeTab == TopDestination.MATCHES)
        LaunchedEffect(expandedNeedsHomePolling) {
          needsHomeLivePolling = expandedNeedsHomePolling
        }

        BackHandler(
          enabled = activeTeamSelection != null ||
            activeLeagueSelection != null ||
            showLivePane ||
            screenState.selectedMatch != null,
        ) {
          when {
            activeTeamSelection != null -> activeTeamSelection = null
            activeLeagueSelection != null -> activeLeagueSelection = null
            showLivePane -> showLivePane = false
            screenState.selectedMatch != null -> matchesViewModel.selectMatchForDetail(null)
          }
        }

        Row(modifier = Modifier.fillMaxSize()) {
          NavigationRail(
            containerColor = tokens.surface,
            contentColor = tokens.textPrimary,
            modifier = Modifier
              .statusBarsPadding()
              .navigationBarsPadding(),
          ) {
            Spacer(modifier = Modifier.height(16.dp))
            TopDestination.entries.forEach { dest ->
              val selected = activeTab == dest && activeLeagueSelection == null && !showLivePane
              NavigationRailItem(
                selected = selected,
                onClick = {
                  showLivePane = false
                  activeLeagueSelection = null
                  activeTeamSelection = null
                  activeTab = dest
                },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes),
                  )
                },
                label = { Text(text = stringResource(dest.labelRes)) },
                colors = NavigationRailItemDefaults.colors(
                  selectedIconColor = tokens.brandAccent,
                  selectedTextColor = tokens.textPrimary,
                  indicatorColor = tokens.brandSubtle,
                  unselectedIconColor = tokens.textSecondary,
                  unselectedTextColor = tokens.textSecondary,
                ),
                modifier = Modifier.testTag(dest.tag),
              )
            }
          }

          VerticalDivider(thickness = 0.75.dp, color = tokens.divider)

          Box(
            modifier = Modifier
              .width(420.dp)
              .fillMaxHeight(),
          ) {
            val leagueSelection = activeLeagueSelection
            if (leagueSelection != null) {
              ScopedPaneViewModelStoreOwner(key = "league_${leagueSelection.leagueSlug}") {
                val leagueVm: LeagueMatchesViewModel = viewModel(
                  key = "league_${leagueSelection.leagueSlug}",
                  factory = LeagueMatchesViewModel.Factory(
                    repository = repository,
                    leagueSlug = leagueSelection.leagueSlug,
                    leagueName = leagueSelection.leagueName,
                    leagueLogoUrl = leagueSelection.leagueLogoUrl,
                  ),
                )
                val leagueState by leagueVm.screenState.collectAsStateWithLifecycle()
                LeagueMatchesScreen(
                  state = leagueState,
                  selectedMatchId = screenState.selectedMatch?.id,
                  favoriteTeamIds = screenState.favoriteTeamIds,
                  onBack = { activeLeagueSelection = null },
                  onRefresh = leagueVm::refresh,
                  onSelectSection = leagueVm::selectSection,
                  onRetryStandings = leagueVm::retryStandings,
                  onSelectFilter = leagueVm::selectFilter,
                  onSearchQueryChange = leagueVm::updateSearchQuery,
                  onMatchClick = { match ->
                    activeTeamSelection = null
                    matchesViewModel.selectMatchForDetail(match)
                  },
                  onTeamClick = { teamId, teamName, teamLogoUrl, leagueSlug ->
                    activeTeamSelection = TeamMatchesRoute(
                      teamId = teamId,
                      teamName = teamName,
                      teamLogoUrl = teamLogoUrl,
                      leagueSlug = leagueSlug,
                    )
                  },
                )
              }
            } else if (showLivePane) {
              LiveMatchesScreen(
                state = screenState,
                onRefresh = matchesViewModel::refreshLiveToday,
                onCycleTheme = matchesViewModel::cycleThemePreference,
                onHideLeague = { slug -> matchesViewModel.setLeagueVisible(slug, false) },
                onGoToSchedule = {
                  matchesViewModel.selectDate(MatchDay.today())
                  showLivePane = false
                  activeTab = TopDestination.MATCHES
                },
                onLeagueClick = { slug, name, logo ->
                  activeLeagueSelection = LeagueMatchesRoute(slug, name, logo)
                },
                onMatchClick = { match ->
                  activeTeamSelection = null
                  matchesViewModel.selectMatchForDetail(match)
                },
                onBack = { showLivePane = false },
              )
            } else {
              when (activeTab) {
                TopDestination.MATCHES -> MatchesScreen(
                  state = screenState,
                  onSelectDate = matchesViewModel::selectDate,
                  onSelectFilter = matchesViewModel::selectFilter,
                  onToggleOnlyFavorites = matchesViewModel::toggleOnlyFavorites,
                  onSearchQueryChange = matchesViewModel::updateSearchQuery,
                  onRefresh = matchesViewModel::refresh,
                  onCycleTheme = matchesViewModel::cycleThemePreference,
                  onSetLeagueVisible = matchesViewModel::setLeagueVisible,
                  onShowAllLeagues = matchesViewModel::showAllLeagues,
                  onOpenLeaguesTab = { activeTab = TopDestination.LEAGUES },
                  onOpenLive = {
                    matchesViewModel.refreshLiveTodayIfStale()
                    showLivePane = true
                  },
                  onLeagueClick = { slug, name, logo ->
                    activeLeagueSelection = LeagueMatchesRoute(slug, name, logo)
                  },
                  onMatchClick = { match ->
                    activeTeamSelection = null
                    matchesViewModel.selectMatchForDetail(match)
                  },
                )

                TopDestination.COMPETITION -> CompetitionScreen()

                TopDestination.LEAGUES -> LeaguesScreen(
                  leagues = screenState.availableLeagues,
                  hasCustomLeagueOrder = screenState.hasCustomLeagueOrder,
                  favoriteTeams = screenState.favoriteTeams,
                  themePreference = screenState.themePreference,
                  onSelectTheme = matchesViewModel::setThemePreference,
                  onToggleFavoriteTeam = matchesViewModel::toggleFavoriteTeam,
                  onFavoriteTeamClick = { team ->
                    activeTeamSelection = TeamMatchesRoute(
                      teamId = team.id,
                      teamName = team.arabicName,
                      teamLogoUrl = team.logoUrl,
                      leagueSlug = "all",
                    )
                  },
                  onSetLeagueVisible = matchesViewModel::setLeagueVisible,
                  onSaveLeagueOrder = matchesViewModel::saveLeagueOrder,
                  onResetLeagueOrder = matchesViewModel::resetLeagueOrder,
                  onShowAll = matchesViewModel::showAllLeagues,
                  onShowTopOnly = matchesViewModel::showOnlyTopLeagues,
                  onHideAll = matchesViewModel::hideAllLeagues,
                  onLeagueClick = { option ->
                    activeLeagueSelection = LeagueMatchesRoute(
                      leagueSlug = option.slug,
                      leagueName = option.arabicName,
                      leagueLogoUrl = option.logoUrl,
                    )
                  },
                )
              }
            }
          }

          VerticalDivider(thickness = 0.75.dp, color = tokens.divider)

          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight(),
          ) {
            val teamSelection = activeTeamSelection
            val activeMatch = screenState.selectedMatch
            if (teamSelection != null) {
              ScopedPaneViewModelStoreOwner(key = "team_${teamSelection.teamId}") {
                val teamVm: TeamMatchesViewModel = viewModel(
                  key = "team_${teamSelection.teamId}",
                  factory = TeamMatchesViewModel.Factory(
                    repository = repository,
                    teamId = teamSelection.teamId,
                    teamArabicName = teamSelection.teamName,
                    teamLogoUrl = teamSelection.teamLogoUrl,
                    hintLeagueSlug = teamSelection.leagueSlug,
                  ),
                )
                val teamState by teamVm.screenState.collectAsStateWithLifecycle()
                TeamMatchesScreen(
                  state = teamState,
                  selectedMatchId = screenState.selectedMatch?.id,
                  favoriteTeamIds = screenState.favoriteTeamIds,
                  onToggleFavoriteTeam = matchesViewModel::toggleFavoriteTeam,
                  onBack = { activeTeamSelection = null },
                  onRefresh = teamVm::refresh,
                  onSelectFilter = teamVm::selectFilter,
                  onSelectCompetition = teamVm::selectCompetition,
                  onSearchQueryChange = teamVm::updateSearchQuery,
                  onMatchClick = { match ->
                    activeTeamSelection = null
                    matchesViewModel.selectMatchForDetail(match)
                  },
                )
              }
            } else if (activeMatch != null) {
              ScopedPaneViewModelStoreOwner(key = "detail_${activeMatch.id}") {
                val detailViewModel: MatchDetailViewModel = viewModel(
                  key = "detail_${activeMatch.id}",
                  factory = MatchDetailViewModel.Factory(
                    repository = repository,
                    leagueSlug = activeMatch.leagueSlug,
                    eventId = activeMatch.id,
                    connectivityObserver = connectivityObserver,
                  ),
                )
                val paneLifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(paneLifecycleOwner, detailViewModel) {
                  val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                      Lifecycle.Event.ON_START -> detailViewModel.setActiveForAutoRefresh(true)
                      Lifecycle.Event.ON_STOP -> detailViewModel.setActiveForAutoRefresh(false)
                      else -> Unit
                    }
                  }
                  detailViewModel.setActiveForAutoRefresh(
                    paneLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
                  )
                  paneLifecycleOwner.lifecycle.addObserver(observer)
                  onDispose {
                    paneLifecycleOwner.lifecycle.removeObserver(observer)
                    detailViewModel.setActiveForAutoRefresh(false)
                  }
                }
                val detailState by detailViewModel.uiState.collectAsStateWithLifecycle()
                val standingsState by detailViewModel.standingsState.collectAsStateWithLifecycle()
                MatchDetailScreen(
                  uiState = detailState,
                  showBackButton = false,
                  standingsState = standingsState,
                  onLoadStandings = detailViewModel::loadStandingsIfNeeded,
                  onRetryStandings = detailViewModel::retryStandings,
                  favoriteTeamIds = screenState.favoriteTeamIds,
                  onToggleFavoriteTeam = matchesViewModel::toggleFavoriteTeam,
                  onTeamClick = { team, leagueSlug ->
                    activeTeamSelection = TeamMatchesRoute(
                      teamId = team.id,
                      teamName = team.arabicName,
                      teamLogoUrl = team.logoUrl,
                      leagueSlug = leagueSlug,
                    )
                  },
                  onLeagueClick = { slug, name, logo ->
                    activeTeamSelection = null
                    activeLeagueSelection = LeagueMatchesRoute(
                      leagueSlug = slug,
                      leagueName = name,
                      leagueLogoUrl = logo,
                    )
                  },
                  onBack = { matchesViewModel.selectMatchForDetail(null) },
                  onRefresh = detailViewModel::refresh,
                )
              }
            } else {
              EmptyMatchSelectionPane()
            }
          }
        }
      } else {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = backStackEntry?.destination
        val compactNeedsHomePolling = currentDestination == null ||
          currentDestination.hasRoute<MatchesTabRoute>() ||
          currentDestination.hasRoute<LiveMatchesRoute>()
        LaunchedEffect(compactNeedsHomePolling) {
          needsHomeLivePolling = compactNeedsHomePolling
        }
        val hideBottomBar = currentDestination?.hasRoute<MatchDetailRoute>() == true ||
          currentDestination?.hasRoute<LeagueMatchesRoute>() == true ||
          currentDestination?.hasRoute<TeamMatchesRoute>() == true ||
          currentDestination?.hasRoute<LiveMatchesRoute>() == true

        fun navigateTopTab(dest: TopDestination) {
          val targetRoute: Any = when (dest) {
            TopDestination.MATCHES -> MatchesTabRoute
            TopDestination.COMPETITION -> CompetitionTabRoute
            TopDestination.LEAGUES -> LeaguesTabRoute
          }
          navController.navigate(targetRoute) {
            popUpTo(navController.graph.findStartDestination().id) {
              saveState = true
            }
            launchSingleTop = true
            restoreState = true
          }
        }

        Scaffold(
          containerColor = tokens.canvas,
          contentWindowInsets = WindowInsets(0, 0, 0, 0),
          bottomBar = {
            if (!hideBottomBar) {
              MalaebCompactBottomBar(
                currentDestination = currentDestination,
                onSelectDestination = ::navigateTopTab,
              )
            }
          },
        ) { innerPadding ->
          NavHost(
            navController = navController,
            startDestination = MatchesTabRoute,
            enterTransition = { fadeIn(animationSpec = tween(180)) },
            exitTransition = { fadeOut(animationSpec = tween(150)) },
            popEnterTransition = { fadeIn(animationSpec = tween(180)) },
            popExitTransition = { fadeOut(animationSpec = tween(150)) },
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding),
          ) {
            composable<MatchesTabRoute> {
              MatchesScreen(
                state = screenState,
                onSelectDate = matchesViewModel::selectDate,
                onSelectFilter = matchesViewModel::selectFilter,
                onToggleOnlyFavorites = matchesViewModel::toggleOnlyFavorites,
                onSearchQueryChange = matchesViewModel::updateSearchQuery,
                onRefresh = matchesViewModel::refresh,
                onCycleTheme = matchesViewModel::cycleThemePreference,
                onSetLeagueVisible = matchesViewModel::setLeagueVisible,
                onShowAllLeagues = matchesViewModel::showAllLeagues,
                onOpenLeaguesTab = { navigateTopTab(TopDestination.LEAGUES) },
                onOpenLive = {
                  matchesViewModel.refreshLiveTodayIfStale()
                  navController.navigate(LiveMatchesRoute) {
                    launchSingleTop = true
                  }
                },
                onLeagueClick = { slug, name, logo ->
                  navController.navigate(
                    LeagueMatchesRoute(
                      leagueSlug = slug,
                      leagueName = name,
                      leagueLogoUrl = logo,
                    ),
                  )
                },
                onMatchClick = { match ->
                  navController.navigate(
                    MatchDetailRoute(
                      leagueSlug = match.leagueSlug,
                      eventId = match.id,
                    ),
                  )
                },
              )
            }

            composable<CompetitionTabRoute> {
              CompetitionScreen()
            }

            composable<LiveMatchesRoute> {
              LiveMatchesScreen(
                state = screenState,
                onRefresh = matchesViewModel::refreshLiveToday,
                onCycleTheme = matchesViewModel::cycleThemePreference,
                onHideLeague = { slug -> matchesViewModel.setLeagueVisible(slug, false) },
                onGoToSchedule = {
                  matchesViewModel.selectDate(MatchDay.today())
                  navController.popBackStack()
                },
                onLeagueClick = { slug, name, logo ->
                  navController.navigate(
                    LeagueMatchesRoute(
                      leagueSlug = slug,
                      leagueName = name,
                      leagueLogoUrl = logo,
                    ),
                  )
                },
                onMatchClick = { match ->
                  navController.navigate(
                    MatchDetailRoute(
                      leagueSlug = match.leagueSlug,
                      eventId = match.id,
                    ),
                  )
                },
                onBack = { navController.popBackStack() },
              )
            }

            composable<LeaguesTabRoute> {
              LeaguesScreen(
                leagues = screenState.availableLeagues,
                hasCustomLeagueOrder = screenState.hasCustomLeagueOrder,
                favoriteTeams = screenState.favoriteTeams,
                themePreference = screenState.themePreference,
                onSelectTheme = matchesViewModel::setThemePreference,
                onToggleFavoriteTeam = matchesViewModel::toggleFavoriteTeam,
                onFavoriteTeamClick = { team ->
                  navController.navigate(
                    TeamMatchesRoute(
                      teamId = team.id,
                      teamName = team.arabicName,
                      teamLogoUrl = team.logoUrl,
                      leagueSlug = "all",
                    ),
                  )
                },
                onSetLeagueVisible = matchesViewModel::setLeagueVisible,
                onSaveLeagueOrder = matchesViewModel::saveLeagueOrder,
                onResetLeagueOrder = matchesViewModel::resetLeagueOrder,
                onShowAll = matchesViewModel::showAllLeagues,
                onShowTopOnly = matchesViewModel::showOnlyTopLeagues,
                onHideAll = matchesViewModel::hideAllLeagues,
                onLeagueClick = { option ->
                  navController.navigate(
                    LeagueMatchesRoute(
                      leagueSlug = option.slug,
                      leagueName = option.arabicName,
                      leagueLogoUrl = option.logoUrl,
                    ),
                  )
                },
              )
            }

            composable<LeagueMatchesRoute> { entry ->
              val route = entry.toRoute<LeagueMatchesRoute>()
              val leagueVm: LeagueMatchesViewModel = viewModel(
                key = "league_${route.leagueSlug}",
                factory = LeagueMatchesViewModel.Factory(
                  repository = repository,
                  leagueSlug = route.leagueSlug,
                  leagueName = route.leagueName,
                  leagueLogoUrl = route.leagueLogoUrl,
                ),
              )
              val leagueState by leagueVm.screenState.collectAsStateWithLifecycle()
              LeagueMatchesScreen(
                state = leagueState,
                selectedMatchId = screenState.selectedMatch?.id,
                favoriteTeamIds = screenState.favoriteTeamIds,
                onBack = { navController.popBackStack() },
                onRefresh = leagueVm::refresh,
                onSelectSection = leagueVm::selectSection,
                onRetryStandings = leagueVm::retryStandings,
                onSelectFilter = leagueVm::selectFilter,
                onSearchQueryChange = leagueVm::updateSearchQuery,
                onMatchClick = { match ->
                  navController.navigate(
                    MatchDetailRoute(
                      leagueSlug = match.leagueSlug,
                      eventId = match.id,
                    ),
                  )
                },
                onTeamClick = { teamId, teamName, teamLogoUrl, leagueSlug ->
                  navController.navigate(
                    TeamMatchesRoute(
                      teamId = teamId,
                      teamName = teamName,
                      teamLogoUrl = teamLogoUrl,
                      leagueSlug = leagueSlug,
                    ),
                  )
                },
              )
            }

            composable<MatchDetailRoute> { entry ->
              val route = entry.toRoute<MatchDetailRoute>()
              val detailViewModel: MatchDetailViewModel = viewModel(
                key = "detail_${route.eventId}",
                factory = MatchDetailViewModel.Factory(
                  repository = repository,
                  leagueSlug = route.leagueSlug,
                  eventId = route.eventId,
                  connectivityObserver = connectivityObserver,
                ),
              )
              DisposableEffect(entry, detailViewModel) {
                val observer = LifecycleEventObserver { _, event ->
                  when (event) {
                    Lifecycle.Event.ON_START -> detailViewModel.setActiveForAutoRefresh(true)
                    Lifecycle.Event.ON_STOP -> detailViewModel.setActiveForAutoRefresh(false)
                    else -> Unit
                  }
                }
                detailViewModel.setActiveForAutoRefresh(
                  entry.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
                )
                entry.lifecycle.addObserver(observer)
                onDispose {
                  entry.lifecycle.removeObserver(observer)
                  detailViewModel.setActiveForAutoRefresh(false)
                }
              }
              val detailState by detailViewModel.uiState.collectAsStateWithLifecycle()
              val standingsState by detailViewModel.standingsState.collectAsStateWithLifecycle()
              MatchDetailScreen(
                uiState = detailState,
                showBackButton = true,
                standingsState = standingsState,
                onLoadStandings = detailViewModel::loadStandingsIfNeeded,
                onRetryStandings = detailViewModel::retryStandings,
                favoriteTeamIds = screenState.favoriteTeamIds,
                onToggleFavoriteTeam = matchesViewModel::toggleFavoriteTeam,
                onTeamClick = { team, leagueSlug ->
                  navController.navigate(
                    TeamMatchesRoute(
                      teamId = team.id,
                      teamName = team.arabicName,
                      teamLogoUrl = team.logoUrl,
                      leagueSlug = leagueSlug,
                    ),
                  )
                },
                onLeagueClick = { slug, name, logo ->
                  navController.navigate(
                    LeagueMatchesRoute(
                      leagueSlug = slug,
                      leagueName = name,
                      leagueLogoUrl = logo,
                    ),
                  )
                },
                onBack = { navController.popBackStack() },
                onRefresh = detailViewModel::refresh,
              )
            }

            composable<TeamMatchesRoute> { entry ->
              val route = entry.toRoute<TeamMatchesRoute>()
              val teamVm: TeamMatchesViewModel = viewModel(
                key = "team_${route.teamId}",
                factory = TeamMatchesViewModel.Factory(
                  repository = repository,
                  teamId = route.teamId,
                  teamArabicName = route.teamName,
                  teamLogoUrl = route.teamLogoUrl,
                  hintLeagueSlug = route.leagueSlug,
                ),
              )
              val teamState by teamVm.screenState.collectAsStateWithLifecycle()
              TeamMatchesScreen(
                state = teamState,
                selectedMatchId = screenState.selectedMatch?.id,
                favoriteTeamIds = screenState.favoriteTeamIds,
                onToggleFavoriteTeam = matchesViewModel::toggleFavoriteTeam,
                onBack = { navController.popBackStack() },
                onRefresh = teamVm::refresh,
                onSelectFilter = teamVm::selectFilter,
                onSelectCompetition = teamVm::selectCompetition,
                onSearchQueryChange = teamVm::updateSearchQuery,
                onMatchClick = { match ->
                  navController.navigate(
                    MatchDetailRoute(
                      leagueSlug = match.leagueSlug,
                      eventId = match.id,
                    ),
                  )
                },
              )
            }
          }
        }
      }

      AnimatedVisibility(
        visible = showSplash,
        exit = fadeOut(
          animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        ) + scaleOut(
          targetScale = 1.06f,
          animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        ),
      ) {
        SplashScreen()
      }
    }
  }
}

@Composable
internal fun ScopedPaneViewModelStoreOwner(
  key: Any,
  content: @Composable () -> Unit,
) {
  val owner = remember(key) {
    object : ViewModelStoreOwner {
      override val viewModelStore: ViewModelStore = ViewModelStore()
    }
  }
  DisposableEffect(owner) {
    onDispose {
      owner.viewModelStore.clear()
    }
  }
  CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
    content()
  }
}

@Composable
private fun MalaebCompactBottomBar(
  currentDestination: androidx.navigation.NavDestination?,
  onSelectDestination: (TopDestination) -> Unit,
) {
  val tokens = LocalMalaebColors.current
  Surface(
    color = tokens.surface,
    tonalElevation = 0.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding(),
    ) {
      HorizontalDivider(thickness = 0.75.dp, color = tokens.divider)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
        modifier = Modifier
          .fillMaxWidth()
          .height(58.dp)
          .padding(horizontal = 8.dp),
      ) {
        TopDestination.entries.forEach { dest ->
          val selected = when (dest) {
            TopDestination.MATCHES -> currentDestination?.hasRoute<MatchesTabRoute>() == true
            TopDestination.COMPETITION -> currentDestination?.hasRoute<CompetitionTabRoute>() == true
            TopDestination.LEAGUES -> currentDestination?.hasRoute<LeaguesTabRoute>() == true
          }
          val iconTint = if (selected) tokens.brandAccent else tokens.textSecondary
          val textTint = if (selected) tokens.textPrimary else tokens.textSecondary

          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(MalaebRadius.md))
              .clickable(
                role = Role.Tab,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = { onSelectDestination(dest) },
              )
              .testTag(dest.tag),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .clip(RoundedCornerShape(MalaebRadius.pill))
                .background(if (selected) tokens.brandSubtle else Color.Transparent)
                .padding(horizontal = 14.dp, vertical = 3.dp),
            ) {
              Icon(
                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                contentDescription = stringResource(dest.labelRes),
                tint = iconTint,
                modifier = Modifier.size(20.dp),
              )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = stringResource(dest.labelRes),
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              ),
              color = textTint,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}
