package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.BuildConfig
import com.example.R
import com.example.domain.model.ThemePreference
import com.example.ui.components.LeagueLogoBadge
import com.example.ui.components.MalaebEmptyState
import com.example.ui.components.TeamCrest
import com.example.ui.theme.LocalMalaebColors
import com.example.ui.theme.MalaebRadius
import com.example.ui.theme.MalaebSpacing
import com.example.ui.viewmodel.FavoriteTeamChip
import com.example.ui.viewmodel.LeagueOptionItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun <T> moveItem(
  items: List<T>,
  fromIndex: Int,
  toIndex: Int,
): List<T> {
  if (fromIndex == toIndex || fromIndex !in items.indices || toIndex !in items.indices) {
    return items
  }
  return items.toMutableList().apply {
    val moved = removeAt(fromIndex)
    add(toIndex, moved)
  }
}

internal fun computeDragSwapDirection(
  draggedCenterY: Float,
  prevCenterY: Float?,
  nextCenterY: Float?,
): Int {
  return when {
    prevCenterY != null && draggedCenterY < prevCenterY -> -1
    nextCenterY != null && draggedCenterY > nextCenterY -> 1
    else -> 0
  }
}

@Composable
fun LeaguesScreen(
  leagues: List<LeagueOptionItem>,
  hasCustomLeagueOrder: Boolean = false,
  favoriteTeams: List<FavoriteTeamChip>,
  themePreference: ThemePreference,
  onSelectTheme: (ThemePreference) -> Unit,
  onToggleFavoriteTeam: (String, String?, String?) -> Unit,
  onFavoriteTeamClick: (FavoriteTeamChip) -> Unit = {},
  onSetLeagueVisible: (String, Boolean) -> Unit,
  onSaveLeagueOrder: (List<String>) -> Unit = {},
  onResetLeagueOrder: () -> Unit = {},
  onShowAll: () -> Unit,
  onShowTopOnly: () -> Unit,
  onHideAll: () -> Unit,
  onLeagueClick: (LeagueOptionItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  val focusManager = LocalFocusManager.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val listState = rememberLazyListState()
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current

  var query by remember { mutableStateOf("") }
  var orderedLeagues by remember { mutableStateOf(leagues) }
  var draggedSlug by remember { mutableStateOf<String?>(null) }
  var draggingOffsetY by remember { mutableFloatStateOf(0f) }
  var pendingSavedSlugs by remember { mutableStateOf<List<String>?>(null) }

  val currentOrderedLeagues by rememberUpdatedState(orderedLeagues)
  val currentOnSaveLeagueOrder by rememberUpdatedState(onSaveLeagueOrder)

  LaunchedEffect(leagues, draggedSlug, pendingSavedSlugs) {
    if (draggedSlug == null) {
      val pending = pendingSavedSlugs
      if (pending == null) {
        orderedLeagues = leagues
      } else if (leagues.map { it.slug } == pending) {
        pendingSavedSlugs = null
        orderedLeagues = leagues
      } else {
        val bySlug = leagues.associateBy { it.slug }
        val merged = orderedLeagues.mapNotNull { bySlug[it.slug] }
        val extras = leagues.filter { league -> merged.none { it.slug == league.slug } }
        orderedLeagues = merged + extras
      }
    }
  }

  LaunchedEffect(pendingSavedSlugs) {
    if (pendingSavedSlugs != null) {
      kotlinx.coroutines.delay(500L)
      pendingSavedSlugs = null
    }
  }

  val isFiltering = query.isNotBlank()
  val displayLeagues = remember(orderedLeagues, query) {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) orderedLeagues
    else orderedLeagues.filter {
      it.arabicName.contains(trimmed, ignoreCase = true) ||
        it.slug.contains(trimmed, ignoreCase = true)
    }
  }

  fun performSwapIfNeeded(slug: String) {
    val items = currentOrderedLeagues
    val currentIndex = items.indexOfFirst { it.slug == slug }
    if (currentIndex == -1) return

    val visibleItems = listState.layoutInfo.visibleItemsInfo
    val draggedInfo = visibleItems.firstOrNull { it.key == slug } ?: return
    val draggedCenterY = draggedInfo.offset + draggedInfo.size / 2f + draggingOffsetY

    val prevInfo = if (currentIndex > 0) {
      val prevSlug = items[currentIndex - 1].slug
      visibleItems.firstOrNull { it.key == prevSlug }
    } else {
      null
    }
    val nextInfo = if (currentIndex < items.lastIndex) {
      val nextSlug = items[currentIndex + 1].slug
      visibleItems.firstOrNull { it.key == nextSlug }
    } else {
      null
    }

    val direction = computeDragSwapDirection(
      draggedCenterY = draggedCenterY,
      prevCenterY = prevInfo?.let { it.offset + it.size / 2f },
      nextCenterY = nextInfo?.let { it.offset + it.size / 2f },
    )
    val targetInfo = when (direction) {
      -1 -> prevInfo
      1 -> nextInfo
      else -> null
    } ?: return

    orderedLeagues = moveItem(items, currentIndex, currentIndex + direction)
    draggingOffsetY -= (targetInfo.offset - draggedInfo.offset).toFloat()
    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
  }

  LaunchedEffect(draggedSlug) {
    val activeSlug = draggedSlug ?: return@LaunchedEffect
    val edgeThresholdPx = with(density) { 56.dp.toPx() }
    val maxStepPx = with(density) { 12.dp.toPx() }

    while (draggedSlug == activeSlug) {
      val layoutInfo = listState.layoutInfo
      val draggedInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeSlug }
      if (draggedInfo != null) {
        val visualTop = draggedInfo.offset + draggingOffsetY
        val visualBottom = visualTop + draggedInfo.size
        val viewportStart = layoutInfo.viewportStartOffset.toFloat()
        val viewportEnd = layoutInfo.viewportEndOffset.toFloat()

        val scrollDelta = when {
          visualTop < viewportStart + edgeThresholdPx && listState.canScrollBackward -> {
            val factor = ((viewportStart + edgeThresholdPx - visualTop) / edgeThresholdPx)
              .coerceIn(0f, 1.5f)
            -maxStepPx * factor
          }
          visualBottom > viewportEnd - edgeThresholdPx && listState.canScrollForward -> {
            val factor = ((visualBottom - (viewportEnd - edgeThresholdPx)) / edgeThresholdPx)
              .coerceIn(0f, 1.5f)
            maxStepPx * factor
          }
          else -> 0f
        }

        if (scrollDelta != 0f) {
          val consumed = listState.scrollBy(scrollDelta)
          if (consumed != 0f) {
            draggingOffsetY += consumed
            performSwapIfNeeded(activeSlug)
          }
        }
      }
      delay(16L)
    }
  }

  val removedMsgTemplate = stringResource(R.string.favorite_team_removed)
  val undoLabel = stringResource(R.string.undo_action)
  val enabledCount = leagues.count { it.isVisible }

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
            .padding(horizontal = MalaebSpacing.lg, vertical = MalaebSpacing.sm),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.manage_leagues_title),
              style = MaterialTheme.typography.headlineMedium,
              color = tokens.textPrimary,
            )
            Text(
              text = stringResource(R.string.leagues_enabled_count, enabledCount, leagues.size),
              style = MaterialTheme.typography.bodySmall,
              color = tokens.textSecondary,
            )
          }
          if (hasCustomLeagueOrder) {
            Surface(
              onClick = onResetLeagueOrder,
              shape = RoundedCornerShape(MalaebRadius.pill),
              color = tokens.brandSubtle,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("reset_league_order_button"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.RestartAlt,
                  contentDescription = null,
                  tint = tokens.brandAccent,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = stringResource(R.string.reset_league_order),
                  style = MaterialTheme.typography.labelMedium,
                  color = tokens.brandAccent,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
        HorizontalDivider(thickness = 0.5.dp, color = tokens.divider)
      }

      LazyColumn(
        state = listState,
        contentPadding = PaddingValues(vertical = MalaebSpacing.md),
        verticalArrangement = Arrangement.Top,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .testTag("leagues_screen_list"),
      ) {
        // Appearance Selector
        item(key = "appearance_selector") {
          Box(modifier = Modifier.padding(bottom = MalaebSpacing.lg)) {
            AppearanceSelectorCard(
              themePreference = themePreference,
              onSelectTheme = onSelectTheme,
            )
          }
        }

        // Favorite Teams Strip or Onboarding Hint
        if (favoriteTeams.isNotEmpty()) {
          item(key = "favorite_teams_strip") {
            Box(modifier = Modifier.padding(bottom = MalaebSpacing.lg)) {
              FavoriteTeamsSection(
                favoriteTeams = favoriteTeams,
                onTeamClick = onFavoriteTeamClick,
                onRemoveTeam = { team ->
                  onToggleFavoriteTeam(team.id, team.arabicName, team.logoUrl)
                  scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                      message = String.format(removedMsgTemplate, team.arabicName),
                      actionLabel = undoLabel,
                      duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                      onToggleFavoriteTeam(team.id, team.arabicName, team.logoUrl)
                    }
                  }
                },
              )
            }
          }
        } else {
          item(key = "favorite_teams_hint") {
            Surface(
              shape = RoundedCornerShape(MalaebRadius.lg),
              color = tokens.surface,
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MalaebSpacing.lg)
                .padding(bottom = MalaebSpacing.lg),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MalaebSpacing.sm),
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = MalaebSpacing.md, vertical = MalaebSpacing.sm + 2.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.StarOutline,
                  contentDescription = null,
                  tint = tokens.goldAccent,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = stringResource(R.string.favorite_teams_empty_hint),
                  style = MaterialTheme.typography.bodySmall,
                  color = tokens.textSecondary,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }

        // Pill Search + Flat Preset Actions + Drag Hint
        item(key = "leagues_search_presets") {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = MalaebSpacing.lg)
              .padding(bottom = MalaebSpacing.sm),
          ) {
            Surface(
              shape = RoundedCornerShape(MalaebRadius.pill),
              color = tokens.surfaceElevated,
              modifier = Modifier.fillMaxWidth(),
            ) {
              TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                  Text(
                    text = stringResource(R.string.leagues_search_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textTertiary,
                  )
                },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(19.dp),
                  )
                },
                trailingIcon = {
                  if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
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
                  .testTag("leagues_sheet_search"),
              )
            }

            Spacer(modifier = Modifier.height(MalaebSpacing.sm))

            Row(
              horizontalArrangement = Arrangement.spacedBy(MalaebSpacing.sm),
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Surface(
                onClick = onShowAll,
                shape = RoundedCornerShape(MalaebRadius.pill),
                color = tokens.surface,
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("leagues_show_all_button"),
              ) {
                BoxCenterLabel(text = stringResource(R.string.leagues_show_all), color = tokens.textPrimary)
              }

              Surface(
                onClick = onShowTopOnly,
                shape = RoundedCornerShape(MalaebRadius.pill),
                color = tokens.brandSubtle,
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("leagues_top_only_button"),
              ) {
                BoxCenterLabel(text = stringResource(R.string.leagues_top_only), color = tokens.brandAccent)
              }

              TextButton(
                onClick = onHideAll,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("leagues_hide_all_button"),
              ) {
                Text(
                  text = stringResource(R.string.leagues_hide_all),
                  style = MaterialTheme.typography.labelMedium,
                  color = tokens.liveAccent,
                )
              }
            }

            if (displayLeagues.size > 1 && !isFiltering) {
              Spacer(modifier = Modifier.height(MalaebSpacing.xs))
              Text(
                text = stringResource(R.string.leagues_drag_reorder_hint),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textTertiary,
                modifier = Modifier.padding(horizontal = 4.dp),
              )
            }
          }
        }

        // Direct Reorderable Leagues List or Empty Search State
        if (displayLeagues.isEmpty()) {
          item(key = "leagues_empty_state") {
            MalaebEmptyState(
              icon = Icons.Outlined.EmojiEvents,
              title = stringResource(R.string.manage_leagues_title),
              description = stringResource(R.string.empty_leagues_search_desc),
              primaryActionLabel = if (query.isNotEmpty()) stringResource(R.string.clear_search_action) else null,
              onPrimaryAction = if (query.isNotEmpty()) ({ query = "" }) else null,
            )
          }
        } else {
          itemsIndexed(
            items = displayLeagues,
            key = { _, item -> item.slug },
          ) { index, item ->
            val isDragging = draggedSlug == item.slug
            val rowShape = when {
              isDragging -> RoundedCornerShape(MalaebRadius.md)
              displayLeagues.size == 1 -> RoundedCornerShape(MalaebRadius.lg)
              index == 0 -> RoundedCornerShape(topStart = MalaebRadius.lg, topEnd = MalaebRadius.lg)
              index == displayLeagues.lastIndex -> RoundedCornerShape(bottomStart = MalaebRadius.lg, bottomEnd = MalaebRadius.lg)
              else -> RoundedCornerShape(0.dp)
            }

            val rowModifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = MalaebSpacing.lg)
              .zIndex(if (isDragging) 1f else 0f)
              .graphicsLayer {
                translationY = if (isDragging) draggingOffsetY else 0f
                scaleX = if (isDragging) 1.02f else 1f
                scaleY = if (isDragging) 1.02f else 1f
              }
              .let { base ->
                if (isDragging) base else base.animateItem()
              }

            Surface(
              shape = rowShape,
              color = if (isDragging) tokens.surfaceElevated else tokens.surface,
              border = if (isDragging) BorderStroke(1.dp, tokens.brandAccent) else null,
              shadowElevation = if (isDragging) 6.dp else 0.dp,
              modifier = rowModifier,
            ) {
              Column(modifier = Modifier.fillMaxWidth()) {
                LeagueRowItem(
                  item = item,
                  isDragging = isDragging,
                  canDrag = !isFiltering && displayLeagues.size > 1,
                  onLeagueClick = { onLeagueClick(item) },
                  onToggleVisibility = { onSetLeagueVisible(item.slug, !item.isVisible) },
                  dragHandleModifier = Modifier.pointerInput(item.slug, isFiltering, displayLeagues.size) {
                    if (isFiltering || displayLeagues.size <= 1) return@pointerInput
                    detectDragGestures(
                      onDragStart = {
                        draggedSlug = item.slug
                        draggingOffsetY = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                      },
                      onDragEnd = {
                        val active = draggedSlug
                        val snapshot = currentOrderedLeagues.map { it.slug }
                        draggedSlug = null
                        draggingOffsetY = 0f
                        if (active != null) {
                          pendingSavedSlugs = snapshot
                          currentOnSaveLeagueOrder(snapshot)
                        }
                      },
                      onDragCancel = {
                        val active = draggedSlug
                        val snapshot = currentOrderedLeagues.map { it.slug }
                        draggedSlug = null
                        draggingOffsetY = 0f
                        if (active != null) {
                          pendingSavedSlugs = snapshot
                          currentOnSaveLeagueOrder(snapshot)
                        }
                      },
                      onDrag = { change, dragAmount ->
                        change.consume()
                        draggingOffsetY += dragAmount.y
                        performSwapIfNeeded(item.slug)
                      },
                    )
                  },
                )
                if (!isDragging && index < displayLeagues.lastIndex) {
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

        // Enterprise v1.0 App Info Footer
        item(key = "app_info_footer") {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
              .fillMaxWidth()
              .padding(
                start = MalaebSpacing.lg,
                end = MalaebSpacing.lg,
                top = MalaebSpacing.lg,
                bottom = MalaebSpacing.sm,
              )
              .testTag("app_info_footer"),
          ) {
            Text(
              text = stringResource(
                R.string.app_footer_version,
                stringResource(R.string.app_name),
                BuildConfig.VERSION_NAME,
              ),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = tokens.textSecondary,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = stringResource(R.string.app_footer_timezone),
              style = MaterialTheme.typography.labelSmall,
              color = tokens.textTertiary,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AppearanceSelectorCard(
  themePreference: ThemePreference,
  onSelectTheme: (ThemePreference) -> Unit,
) {
  val tokens = LocalMalaebColors.current
  val options: List<Triple<ThemePreference, Int, ImageVector>> = listOf(
    Triple(ThemePreference.SYSTEM, R.string.appearance_system, Icons.Outlined.BrightnessAuto),
    Triple(ThemePreference.DARK, R.string.appearance_dark, Icons.Outlined.DarkMode),
    Triple(ThemePreference.LIGHT, R.string.appearance_light, Icons.Outlined.LightMode),
  )

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = MalaebSpacing.lg),
  ) {
    Text(
      text = stringResource(R.string.appearance_section_title),
      style = MaterialTheme.typography.titleSmall,
      color = tokens.textSecondary,
      modifier = Modifier.padding(horizontal = 2.dp),
    )
    Spacer(modifier = Modifier.height(MalaebSpacing.sm))
    Surface(
      shape = RoundedCornerShape(MalaebRadius.pill),
      color = tokens.surface,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(4.dp),
      ) {
        options.forEach { (pref, labelRes, icon) ->
          val selected = pref == themePreference
          val bg by animateColorAsState(
            targetValue = if (selected) tokens.brandSubtle else Color.Transparent,
            label = "theme_seg_bg",
          )
          Surface(
            onClick = { onSelectTheme(pref) },
            shape = RoundedCornerShape(MalaebRadius.pill),
            color = bg,
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("theme_option_${pref.name.lowercase()}"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            ) {
              Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) tokens.brandAccent else tokens.textSecondary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(5.dp))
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
}

@Composable
private fun FavoriteTeamsSection(
  favoriteTeams: List<FavoriteTeamChip>,
  onTeamClick: (FavoriteTeamChip) -> Unit,
  onRemoveTeam: (FavoriteTeamChip) -> Unit,
) {
  val tokens = LocalMalaebColors.current
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(horizontal = MalaebSpacing.lg),
    ) {
      Icon(
        imageVector = Icons.Filled.Star,
        contentDescription = null,
        tint = tokens.goldAccent,
        modifier = Modifier.size(15.dp),
      )
      Text(
        text = stringResource(R.string.favorite_teams_section, favoriteTeams.size),
        style = MaterialTheme.typography.titleSmall,
        color = tokens.textSecondary,
      )
    }
    Spacer(modifier = Modifier.height(MalaebSpacing.sm))
    LazyRow(
      contentPadding = PaddingValues(horizontal = MalaebSpacing.lg),
      horizontalArrangement = Arrangement.spacedBy(MalaebSpacing.sm),
      modifier = Modifier.fillMaxWidth(),
    ) {
      items(favoriteTeams, key = { "fav_team_${it.id}" }) { team ->
        Surface(
          onClick = { onTeamClick(team) },
          shape = RoundedCornerShape(MalaebRadius.pill),
          color = tokens.surface,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("fav_team_chip_${team.id}"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 2.dp),
          ) {
            TeamCrest(
              logoUrl = team.logoUrl,
              fallbackCode = "",
              contentDescription = team.arabicName,
              teamId = team.id,
              size = 20.dp,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = team.arabicName,
              style = MaterialTheme.typography.labelMedium,
              color = tokens.textPrimary,
              maxLines = 1,
            )
            IconButton(
              onClick = { onRemoveTeam(team) },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("fav_team_remove_${team.id}"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.cd_unfavorite_team),
                tint = tokens.textTertiary,
                modifier = Modifier.size(15.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BoxCenterLabel(
  text: String,
  color: Color,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      color = color,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
    )
  }
}

@Composable
private fun LeagueRowItem(
  item: LeagueOptionItem,
  isDragging: Boolean,
  canDrag: Boolean,
  onLeagueClick: () -> Unit,
  onToggleVisibility: () -> Unit,
  dragHandleModifier: Modifier,
) {
  val tokens = LocalMalaebColors.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onLeagueClick)
      .padding(start = MalaebSpacing.xs, end = MalaebSpacing.md, top = 7.dp, bottom = 7.dp)
      .testTag("league_option_${item.slug}"),
  ) {
    // 6-dot two-column drag button placed FIRST in RTL row -> appears on the RIGHT side
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(48.dp)
        .clip(RoundedCornerShape(MalaebRadius.sm))
        .then(dragHandleModifier)
        .testTag("league_drag_handle_${item.slug}"),
    ) {
      Surface(
        shape = RoundedCornerShape(MalaebRadius.sm),
        color = when {
          isDragging -> tokens.brandSubtle
          canDrag -> tokens.surfaceElevated.copy(alpha = 0.72f)
          else -> tokens.surfaceElevated.copy(alpha = 0.35f)
        },
        border = BorderStroke(
          width = 0.5.dp,
          color = if (isDragging) tokens.brandAccent else tokens.divider,
        ),
        modifier = Modifier.size(width = 36.dp, height = 34.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.DragIndicator,
            contentDescription = stringResource(R.string.cd_drag_reorder_league, item.arabicName),
            tint = when {
              isDragging -> tokens.brandAccent
              canDrag -> tokens.textSecondary
              else -> tokens.textTertiary.copy(alpha = 0.45f)
            },
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }

    Spacer(modifier = Modifier.width(MalaebSpacing.xs))

    LeagueLogoBadge(
      logoUrl = item.logoUrl,
      contentDescription = item.arabicName,
      size = 26.dp,
      leagueSlug = item.slug,
    )
    Spacer(modifier = Modifier.width(MalaebSpacing.md))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = item.arabicName,
        style = MaterialTheme.typography.titleSmall,
        color = if (item.isVisible) tokens.textPrimary else tokens.textSecondary,
        fontWeight = if (isDragging) FontWeight.Bold else FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = when {
          item.matchCountToday == 1 -> stringResource(R.string.single_match_today)
          item.matchCountToday > 1 -> stringResource(R.string.matches_today_count, item.matchCountToday)
          else -> stringResource(R.string.view_season_matches_hint)
        },
        style = MaterialTheme.typography.bodySmall,
        color = if (item.matchCountToday > 0) tokens.tealAccent else tokens.textTertiary,
      )
    }

    Spacer(modifier = Modifier.width(MalaebSpacing.sm))

    Switch(
      checked = item.isVisible,
      onCheckedChange = { onToggleVisibility() },
      colors = SwitchDefaults.colors(
        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
        checkedTrackColor = tokens.winAccent,
        uncheckedThumbColor = tokens.textSecondary,
        uncheckedTrackColor = tokens.surfaceElevated,
        uncheckedBorderColor = Color.Transparent,
      ),
      modifier = Modifier.testTag("league_switch_${item.slug}"),
    )
  }
}
