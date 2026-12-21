package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.network.HttpException
import coil.request.ImageRequest
import coil.size.Scale
import com.example.R
import com.example.data.remote.LeagueCatalog
import com.example.domain.model.ThemePreference
import com.example.ui.theme.LocalMalaebColors
import com.example.ui.theme.MalaebRadius
import com.example.ui.theme.MalaebSpacing

@Composable
fun ThemeIconButton(
  themePreference: ThemePreference,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  val icon = when (themePreference) {
    ThemePreference.SYSTEM -> Icons.Outlined.BrightnessAuto
    ThemePreference.DARK -> Icons.Outlined.DarkMode
    ThemePreference.LIGHT -> Icons.Outlined.LightMode
  }

  IconButton(
    onClick = onClick,
    modifier = modifier
      .minimumInteractiveComponentSize()
      .testTag("toggle_theme_button"),
  ) {
    AnimatedContent(
      targetState = icon,
      label = "theme_icon_anim",
    ) { currentIcon ->
      Icon(
        imageVector = currentIcon,
        contentDescription = stringResource(R.string.cd_toggle_theme),
        tint = if (themePreference == ThemePreference.SYSTEM) tokens.textSecondary else tokens.brandAccent,
        modifier = Modifier.size(21.dp),
      )
    }
  }
}

@Composable
fun LivePulseDot(
  color: Color,
  modifier: Modifier = Modifier,
  size: Dp = 6.dp,
) {
  val transition = rememberInfiniteTransition(label = "live_pulse")
  val alpha by transition.animateFloat(
    initialValue = 1f,
    targetValue = 0.25f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 900),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulse_alpha",
  )
  Box(
    modifier = modifier
      .size(size)
      .alpha(alpha)
      .clip(CircleShape)
      .background(color),
  )
}

@Composable
fun rememberLiveClockDisplay(match: com.example.domain.model.MatchItem): String {
  val isTicking = match.status == com.example.domain.model.MatchStatus.LIVE &&
    com.example.domain.model.isRunningLiveClock(match.minuteDisplay)
  var nowMs by remember(
    match.id,
    match.status,
    match.minuteDisplay,
    match.liveClockSeconds,
    match.clockFetchedAtMs,
  ) {
    mutableLongStateOf(System.currentTimeMillis())
  }
  LaunchedEffect(
    match.id,
    isTicking,
    match.minuteDisplay,
    match.liveClockSeconds,
    match.clockFetchedAtMs,
  ) {
    if (!isTicking) return@LaunchedEffect
    while (true) {
      kotlinx.coroutines.delay(1_000L)
      nowMs = System.currentTimeMillis()
    }
  }
  return if (isTicking) {
    com.example.domain.model.formatLiveClockWithSeconds(match, nowMs)
  } else {
    match.minuteDisplay
  }
}

internal fun buildLogoCacheKey(
  logoUrl: String?,
  teamId: String? = null,
  targetPx: Int = 160,
): String? {
  val cleanId = teamId?.trim()?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
  if (cleanId != null) return "team_${cleanId}_$targetPx"
  val normalized = normalizeLogoUrl(logoUrl) ?: return null
  val espnPath = extractEspnCdnPath(normalized)
  return if (espnPath != null) "path_${espnPath}_$targetPx" else "url_${normalized}_$targetPx"
}

internal fun buildLogoAttemptUrls(
  logoUrl: String?,
  teamId: String? = null,
  targetPx: Int = 128,
): List<String> {
  val sizePx = targetPx.coerceIn(96, 256)
  val normalized = normalizeLogoUrl(logoUrl)
  val cleanId = teamId?.trim()?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }

  val attempts = LinkedHashSet<String>()

  if (normalized != null) {
    val espnPath = extractEspnCdnPath(normalized)
    if (espnPath != null && !normalized.contains("/combiner/i", ignoreCase = true)) {
      attempts.add("https://a1.espncdn.com/combiner/i?img=$espnPath&w=$sizePx&h=$sizePx&transparent=true")
      attempts.add("https://a.espncdn.com/combiner/i?img=$espnPath&w=$sizePx&h=$sizePx&transparent=true")
      attempts.add("https://a1.espncdn.com$espnPath")
      attempts.add(normalized)
    } else {
      attempts.add(normalized)
      if (espnPath != null) {
        attempts.add("https://a1.espncdn.com$espnPath")
      }
    }
  }

  if (cleanId != null) {
    val defaultPath = "/i/teamlogos/soccer/500/$cleanId.png"
    attempts.add("https://a1.espncdn.com/combiner/i?img=$defaultPath&w=$sizePx&h=$sizePx&transparent=true")
    attempts.add("https://a.espncdn.com/combiner/i?img=$defaultPath&w=$sizePx&h=$sizePx&transparent=true")
    attempts.add("https://a1.espncdn.com$defaultPath")
    attempts.add("https://a.espncdn.com$defaultPath")
  }

  val cacheKey = buildLogoCacheKey(logoUrl = logoUrl, teamId = teamId, targetPx = sizePx)
  return LogoCdnRouter.orderAttempts(cacheKey = cacheKey, candidates = attempts.toList())
}

private fun normalizeLogoUrl(logoUrl: String?): String? {
  return logoUrl?.trim()?.takeIf { it.isNotBlank() }?.let { raw ->
    when {
      raw.startsWith("//") -> "https:$raw"
      raw.startsWith("http://", ignoreCase = true) -> "https://" + raw.substring(7)
      raw.startsWith("/i/") -> "https://a.espncdn.com$raw"
      else -> raw
    }
  }
}

private fun extractEspnCdnPath(url: String): String? {
  val marker = "espncdn.com"
  val idx = url.indexOf(marker, ignoreCase = true)
  if (idx < 0) return null
  val afterHost = url.substring(idx + marker.length).substringBefore('?')
  return if (afterHost.startsWith("/i/")) afterHost else null
}

internal fun buildLeagueLogoCacheKey(
  logoUrl: String?,
  leagueSlug: String? = null,
  targetPx: Int = 128,
): String? {
  val canonical = LeagueCatalog.canonicalSlugOrSelf(leagueSlug)
    .takeIf { it.isNotBlank() && it != "all" }
    ?: LeagueCatalog.canonicalSlugByLogoUrl(logoUrl)
  if (!canonical.isNullOrBlank()) {
    return "league_${canonical}_$targetPx"
  }
  return buildLogoCacheKey(logoUrl = logoUrl, teamId = null, targetPx = targetPx)
}

internal fun buildLeagueLogoAttemptUrls(
  logoUrl: String?,
  leagueSlug: String? = null,
  targetPx: Int = 128,
): List<String> {
  val sizePx = targetPx.coerceIn(96, 256)
  val rawCandidates = LeagueCatalog.allLogoCandidatesForLeague(
    slug = leagueSlug,
    primaryUrl = normalizeLogoUrl(logoUrl),
  )
  val attempts = LinkedHashSet<String>()
  for (raw in rawCandidates) {
    val normalized = normalizeLogoUrl(raw) ?: continue
    val espnPath = extractEspnCdnPath(normalized)
    if (espnPath != null && !normalized.contains("/combiner/i", ignoreCase = true)) {
      attempts.add("https://a1.espncdn.com/combiner/i?img=$espnPath&w=$sizePx&h=$sizePx&transparent=true")
      attempts.add("https://a.espncdn.com/combiner/i?img=$espnPath&w=$sizePx&h=$sizePx&transparent=true")
      attempts.add("https://a1.espncdn.com$espnPath")
      attempts.add(normalized)
    } else {
      attempts.add(normalized)
      if (espnPath != null) {
        attempts.add("https://a1.espncdn.com$espnPath")
      }
    }
  }
  val cacheKey = buildLeagueLogoCacheKey(
    logoUrl = logoUrl,
    leagueSlug = leagueSlug,
    targetPx = sizePx,
  )
  return LogoCdnRouter.orderAttempts(cacheKey = cacheKey, candidates = attempts.toList())
}

private fun isNotFoundImageError(throwable: Throwable): Boolean {
  var current: Throwable? = throwable
  while (current != null) {
    if ((current as? HttpException)?.response?.code == 404) return true
    current = current.cause
  }
  return false
}

private fun nextDistinctAttemptIndex(
  attemptUrls: List<String>,
  currentIndex: Int,
  failedUrl: String,
  isNotFound: Boolean,
): Int {
  var nextIdx = currentIndex + 1
  if (!isNotFound) return nextIdx
  while (nextIdx < attemptUrls.size && LogoCdnRouter.isSameMissingAsset(failedUrl, attemptUrls[nextIdx])) {
    nextIdx++
  }
  return nextIdx
}

@Composable
fun TeamCrest(
  logoUrl: String?,
  fallbackCode: String,
  contentDescription: String,
  modifier: Modifier = Modifier,
  teamId: String? = null,
  size: Dp = 28.dp,
) {
  val tokens = LocalMalaebColors.current
  val context = LocalContext.current
  val imageLoader = remember(context) { MalaebImageLoader.get(context) }
  val targetPx = 160
  val cacheKey = remember(logoUrl, teamId) {
    buildLogoCacheKey(logoUrl = logoUrl, teamId = teamId, targetPx = targetPx)
  }
  val attemptUrls = remember(logoUrl, teamId) {
    buildLogoAttemptUrls(logoUrl = logoUrl, teamId = teamId, targetPx = targetPx)
  }
  val networkEpoch by MalaebImageLoader.networkEpoch.collectAsState()
  var attemptIndex by remember(attemptUrls) { mutableIntStateOf(0) }
  LaunchedEffect(networkEpoch, attemptUrls) {
    if (networkEpoch > 0 && attemptIndex >= attemptUrls.size) {
      attemptIndex = 0
    }
  }
  val activeUrl = attemptUrls.getOrNull(attemptIndex)

  if (activeUrl != null) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = modifier
        .size(size)
        .clip(CircleShape)
        .background(
          if (tokens.isDark) Color.White.copy(alpha = 0.07f)
          else tokens.surfaceElevated.copy(alpha = 0.7f),
        )
        .padding(2.5.dp),
    ) {
      key(activeUrl) {
        val request = remember(context, activeUrl, cacheKey) {
          ImageRequest.Builder(context)
            .data(activeUrl)
            .apply {
              if (cacheKey != null) {
                memoryCacheKey(cacheKey)
                diskCacheKey(cacheKey)
              }
            }
            .size(targetPx, targetPx)
            .scale(Scale.FIT)
            .crossfade(false)
            .allowHardware(true)
            .build()
        }
        AsyncImage(
          model = request,
          imageLoader = imageLoader,
          contentDescription = contentDescription,
          contentScale = ContentScale.Fit,
          onSuccess = {
            LogoCdnRouter.markUrlSucceeded(cacheKey = cacheKey, url = activeUrl)
          },
          onError = { error ->
            val isNotFound = isNotFoundImageError(error.result.throwable)
            if (isNotFound) {
              LogoCdnRouter.markPathNotFound(activeUrl)
            } else {
              LogoCdnRouter.markHostFailed(activeUrl)
            }
            if (attemptIndex < attemptUrls.size) {
              attemptIndex = nextDistinctAttemptIndex(
                attemptUrls = attemptUrls,
                currentIndex = attemptIndex,
                failedUrl = activeUrl,
                isNotFound = isNotFound,
              )
            }
          },
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  } else {
    FallbackCrestBadge(
      fallbackCode = fallbackCode,
      size = size,
      modifier = modifier,
    )
  }
}

@Composable
fun LeagueLogoBadge(
  logoUrl: String?,
  contentDescription: String,
  modifier: Modifier = Modifier,
  size: Dp = 22.dp,
  leagueSlug: String? = null,
) {
  val tokens = LocalMalaebColors.current
  val context = LocalContext.current
  val imageLoader = remember(context) { MalaebImageLoader.get(context) }
  val cacheKey = remember(logoUrl, leagueSlug) {
    buildLeagueLogoCacheKey(logoUrl = logoUrl, leagueSlug = leagueSlug, targetPx = 128)
  }
  val attemptUrls = remember(logoUrl, leagueSlug) {
    buildLeagueLogoAttemptUrls(logoUrl = logoUrl, leagueSlug = leagueSlug, targetPx = 128)
  }
  val networkEpoch by MalaebImageLoader.networkEpoch.collectAsState()
  var attemptIndex by remember(attemptUrls) { mutableIntStateOf(0) }
  LaunchedEffect(networkEpoch, attemptUrls) {
    if (networkEpoch > 0 && attemptIndex >= attemptUrls.size) {
      attemptIndex = 0
    }
  }
  val activeUrl = attemptUrls.getOrNull(attemptIndex)

  Surface(
    shape = CircleShape,
    color = tokens.crestPlate.copy(alpha = 0.94f),
    modifier = modifier.size(size),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .fillMaxSize()
        .padding(2.5.dp),
    ) {
      if (activeUrl != null) {
        key(activeUrl) {
          val request = remember(context, activeUrl, cacheKey) {
            ImageRequest.Builder(context)
              .data(activeUrl)
              .apply {
                if (cacheKey != null) {
                  memoryCacheKey(cacheKey)
                  diskCacheKey(cacheKey)
                }
              }
              .size(128, 128)
              .scale(Scale.FIT)
              .crossfade(false)
              .allowHardware(true)
              .build()
          }
          AsyncImage(
            model = request,
            imageLoader = imageLoader,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            onSuccess = {
              LogoCdnRouter.markUrlSucceeded(cacheKey = cacheKey, url = activeUrl)
            },
            onError = { error ->
              val isNotFound = isNotFoundImageError(error.result.throwable)
              if (isNotFound) {
                LogoCdnRouter.markPathNotFound(activeUrl)
              } else {
                LogoCdnRouter.markHostFailed(activeUrl)
              }
              if (attemptIndex < attemptUrls.size) {
                attemptIndex = nextDistinctAttemptIndex(
                  attemptUrls = attemptUrls,
                  currentIndex = attemptIndex,
                  failedUrl = activeUrl,
                  isNotFound = isNotFound,
                )
              }
            },
            modifier = Modifier.fillMaxSize(),
          )
        }
      } else {
        Icon(
          imageVector = Icons.Outlined.EmojiEvents,
          contentDescription = contentDescription,
          tint = tokens.brandAccent,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}

@Composable
private fun FallbackCrestBadge(
  fallbackCode: String,
  size: Dp,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  val cleanCode = fallbackCode.trim().take(3)
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .size(size)
      .clip(CircleShape)
      .background(if (cleanCode.isNotEmpty()) tokens.brandSubtle else tokens.surfaceElevated),
  ) {
    if (cleanCode.isNotEmpty()) {
      Text(
        text = cleanCode,
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = if (size >= 40.dp) 12.sp else 9.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.sp,
        ),
        color = tokens.brandAccent,
        maxLines = 1,
        textAlign = TextAlign.Center,
      )
    } else {
      Icon(
        imageVector = Icons.Outlined.SportsSoccer,
        contentDescription = null,
        tint = tokens.textTertiary,
        modifier = Modifier.size(size * 0.55f),
      )
    }
  }
}

@Composable
fun MalaebSkeletonFeed(
  includeFeaturedSkeleton: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  val transition = rememberInfiniteTransition(label = "skeleton")
  val alpha by transition.animateFloat(
    initialValue = 0.35f,
    targetValue = 0.72f,
    animationSpec = infiniteRepeatable(
      animation = tween(850),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "skeleton_alpha",
  )

  LazyColumn(
    contentPadding = PaddingValues(vertical = MalaebSpacing.md),
    verticalArrangement = Arrangement.spacedBy(MalaebSpacing.lg),
    modifier = modifier
      .fillMaxSize()
      .testTag("loading_skeleton"),
  ) {
    if (includeFeaturedSkeleton) {
      item {
        LazyRow(
          contentPadding = PaddingValues(horizontal = MalaebSpacing.lg),
          horizontalArrangement = Arrangement.spacedBy(MalaebSpacing.md),
          modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha),
        ) {
          items(2) {
            Surface(
              shape = RoundedCornerShape(MalaebRadius.lg),
              color = tokens.surface,
              modifier = Modifier
                .width(264.dp)
                .height(116.dp),
            ) {}
          }
        }
      }
    }

    items(2) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = MalaebSpacing.lg)
          .alpha(alpha),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = MalaebSpacing.xs, vertical = MalaebSpacing.sm),
        ) {
          Box(
            modifier = Modifier
              .size(20.dp)
              .clip(CircleShape)
              .background(tokens.surfaceElevated),
          )
          Spacer(modifier = Modifier.width(MalaebSpacing.sm))
          Box(
            modifier = Modifier
              .width(120.dp)
              .height(13.dp)
              .clip(RoundedCornerShape(MalaebRadius.xs))
              .background(tokens.surfaceElevated),
          )
        }
        Surface(
          shape = RoundedCornerShape(MalaebRadius.lg),
          color = tokens.surface,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(horizontal = MalaebSpacing.lg, vertical = MalaebSpacing.sm)) {
            repeat(3) { row ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = MalaebSpacing.md),
              ) {
                Box(
                  modifier = Modifier
                    .width(86.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(MalaebRadius.xs))
                    .background(tokens.surfaceElevated),
                )
                Box(
                  modifier = Modifier
                    .width(42.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(MalaebRadius.xs))
                    .background(tokens.surfaceElevated),
                )
                Box(
                  modifier = Modifier
                    .width(86.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(MalaebRadius.xs))
                    .background(tokens.surfaceElevated),
                )
              }
              if (row < 2) {
                HorizontalDivider(thickness = 0.5.dp, color = tokens.divider)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun MalaebEmptyState(
  icon: ImageVector,
  title: String,
  description: String,
  primaryActionLabel: String? = null,
  onPrimaryAction: (() -> Unit)? = null,
  secondaryActionLabel: String? = null,
  onSecondaryAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier = modifier
      .fillMaxSize()
      .padding(MalaebSpacing.xxl)
      .testTag("empty_matches_view"),
  ) {
    Surface(
      shape = CircleShape,
      color = tokens.surface,
      modifier = Modifier.size(64.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = tokens.brandAccent,
          modifier = Modifier.size(28.dp),
        )
      }
    }
    Spacer(modifier = Modifier.height(MalaebSpacing.lg))
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge,
      color = tokens.textPrimary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = description,
      style = MaterialTheme.typography.bodyMedium,
      color = tokens.textSecondary,
      textAlign = TextAlign.Center,
    )
    if (primaryActionLabel != null && onPrimaryAction != null) {
      Spacer(modifier = Modifier.height(MalaebSpacing.xl))
      Row(horizontalArrangement = Arrangement.spacedBy(MalaebSpacing.sm)) {
        if (secondaryActionLabel != null && onSecondaryAction != null) {
          FilledTonalButton(
            onClick = onSecondaryAction,
            shape = RoundedCornerShape(MalaebRadius.pill),
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Text(text = secondaryActionLabel)
          }
        }
        Button(
          onClick = onPrimaryAction,
          shape = RoundedCornerShape(MalaebRadius.pill),
          colors = ButtonDefaults.buttonColors(
            containerColor = tokens.brandAccent,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Text(text = primaryActionLabel)
        }
      }
    }
  }
}

@Composable
fun MalaebErrorState(
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier = modifier
      .fillMaxSize()
      .padding(MalaebSpacing.xxl)
      .testTag("error_matches_view"),
  ) {
    Surface(
      shape = CircleShape,
      color = tokens.liveSubtle,
      modifier = Modifier.size(64.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Outlined.WifiOff,
          contentDescription = null,
          tint = tokens.liveAccent,
          modifier = Modifier.size(28.dp),
        )
      }
    }
    Spacer(modifier = Modifier.height(MalaebSpacing.lg))
    Text(
      text = stringResource(R.string.error_loading_title),
      style = MaterialTheme.typography.titleLarge,
      color = tokens.textPrimary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = stringResource(R.string.error_loading_desc),
      style = MaterialTheme.typography.bodyMedium,
      color = tokens.textSecondary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(MalaebSpacing.xl))
    Button(
      onClick = onRetry,
      shape = RoundedCornerShape(MalaebRadius.pill),
      colors = ButtonDefaults.buttonColors(
        containerColor = tokens.brandAccent,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ),
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .testTag("retry_button"),
    ) {
      Text(text = stringResource(R.string.retry))
    }
  }
}
