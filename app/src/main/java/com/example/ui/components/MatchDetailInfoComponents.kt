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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tv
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.MatchDay
import com.example.domain.model.MatchDetailData
import com.example.domain.model.RecentMatchResult
import com.example.ui.theme.LocalMalaebColors
import com.example.ui.theme.MalaebRadius
import com.example.ui.theme.MalaebSpacing
import com.example.ui.theme.tabularNumeric
import java.text.SimpleDateFormat
import java.util.Locale

private data class DetailInfoRowModel(
  val icon: ImageVector,
  val label: String,
  val value: String,
  val iconTint: Color = Color.Unspecified,
  val iconBg: Color = Color.Unspecified,
  val leagueLogoUrl: String? = null,
  val onClick: (() -> Unit)? = null,
)

@Composable
fun MatchDetailsInfoTab(
  data: MatchDetailData,
  onLeagueClick: (leagueSlug: String, leagueName: String, leagueLogoUrl: String?) -> Unit = { _, _, _ -> },
  onTeamClick: (teamId: String, teamName: String, teamLogoUrl: String?, leagueSlug: String) -> Unit = { _, _, _, _ -> },
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current
  val match = data.match

  val formattedDate = remember(match.epochMillis, match.kickoffTimeFormatted) {
    if (match.epochMillis > 0L) {
      val arabicLocale = Locale.forLanguageTag("ar")
      val datePart = SimpleDateFormat("EEEE، d MMMM yyyy", arabicLocale).apply {
        timeZone = MatchDay.MAKKAH_TIMEZONE
      }.format(match.epochMillis)
      "$datePart • ${match.kickoffTimeFormatted}"
    } else {
      match.kickoffTimeFormatted
    }
  }

  val stadiumDisplay = listOfNotNull(
    match.venueName?.takeIf { it.isNotBlank() },
    match.venueCity?.takeIf { it.isNotBlank() },
  ).distinct().joinToString("، ")

  val rows = buildList {
    add(
      DetailInfoRowModel(
        icon = Icons.Outlined.EmojiEvents,
        label = stringResource(R.string.detail_competition_label),
        value = match.leagueArabicName,
        iconTint = tokens.goldAccent,
        iconBg = tokens.goldSubtle,
        leagueLogoUrl = match.leagueLogoUrl,
        onClick = { onLeagueClick(match.leagueSlug, match.leagueArabicName, match.leagueLogoUrl) },
      ),
    )
    if (!data.roundLabel.isNullOrBlank()) {
      add(
        DetailInfoRowModel(
          icon = Icons.Outlined.Flag,
          label = stringResource(R.string.detail_round_label),
          value = data.roundLabel,
          iconTint = tokens.violetAccent,
          iconBg = tokens.violetSubtle,
        ),
      )
    }
    add(
      DetailInfoRowModel(
        icon = Icons.Outlined.Schedule,
        label = stringResource(R.string.detail_date_time_label),
        value = formattedDate,
        iconTint = tokens.brandAccent,
        iconBg = tokens.brandSubtle,
      ),
    )
    if (stadiumDisplay.isNotBlank()) {
      add(
        DetailInfoRowModel(
          icon = Icons.Outlined.LocationOn,
          label = stringResource(R.string.detail_stadium_label),
          value = stadiumDisplay,
          iconTint = tokens.winAccent,
          iconBg = tokens.winSubtle,
        ),
      )
    }
    if (!data.attendance.isNullOrBlank()) {
      add(
        DetailInfoRowModel(
          icon = Icons.Outlined.Groups,
          label = stringResource(R.string.detail_attendance_label),
          value = data.attendance,
          iconTint = tokens.tealAccent,
          iconBg = tokens.tealSubtle,
        ),
      )
    }
    if (!data.refereeName.isNullOrBlank()) {
      add(
        DetailInfoRowModel(
          icon = Icons.Outlined.Person,
          label = stringResource(R.string.detail_referee_label),
          value = data.refereeName,
          iconTint = tokens.upcomingAccent,
          iconBg = tokens.upcomingSubtle,
        ),
      )
    }
    if (!data.commentatorName.isNullOrBlank()) {
      add(
        DetailInfoRowModel(
          icon = Icons.Outlined.Mic,
          label = stringResource(R.string.detail_commentator_label),
          value = data.commentatorName,
          iconTint = tokens.awayAccent,
          iconBg = tokens.awaySubtle,
        ),
      )
    }
    if (data.broadcasters.isNotEmpty()) {
      add(
        DetailInfoRowModel(
          icon = Icons.Outlined.Tv,
          label = stringResource(R.string.detail_broadcasters_label),
          value = data.broadcasters.joinToString(" • "),
          iconTint = tokens.liveAccent,
          iconBg = tokens.liveSubtle,
        ),
      )
    }
  }

  val hasRecentForm = data.homeRecentGames.isNotEmpty() ||
    data.awayRecentGames.isNotEmpty() ||
    !data.homeFormString.isNullOrBlank() ||
    !data.awayFormString.isNullOrBlank()

  LazyColumn(
    contentPadding = PaddingValues(MalaebSpacing.md),
    verticalArrangement = Arrangement.spacedBy(MalaebSpacing.sm),
    modifier = modifier
      .fillMaxSize()
      .testTag("details_info_list"),
  ) {
    item(key = "match_details_card") {
      Surface(
        shape = RoundedCornerShape(MalaebRadius.lg),
        color = tokens.surface,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          rows.forEachIndexed { index, row ->
            val rowModifier = if (row.onClick != null) {
              Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = row.onClick)
                .padding(horizontal = MalaebSpacing.md, vertical = 10.dp)
                .testTag("detail_competition_row")
            } else {
              Modifier
                .fillMaxWidth()
                .padding(horizontal = MalaebSpacing.md, vertical = 9.dp)
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = rowModifier,
            ) {
              val badgeLogo = row.leagueLogoUrl
                ?: if (row.onClick != null) com.example.data.remote.LeagueCatalog.fallbackLeagueLogoUrl(match.leagueSlug) else null
              if (badgeLogo != null) {
                LeagueLogoBadge(
                  logoUrl = badgeLogo,
                  contentDescription = row.value,
                  size = 24.dp,
                  leagueSlug = match.leagueSlug,
                )
              } else {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (row.iconBg != Color.Unspecified) row.iconBg else tokens.brandSubtle),
                ) {
                  Icon(
                    imageVector = row.icon,
                    contentDescription = null,
                    tint = if (row.iconTint != Color.Unspecified) row.iconTint else tokens.brandAccent,
                    modifier = Modifier.size(13.dp),
                  )
                }
              }

              Spacer(modifier = Modifier.width(MalaebSpacing.sm))

              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = row.label,
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                  color = tokens.textTertiary,
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                  text = row.value,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                  color = tokens.textPrimary,
                )
              }

              if (row.onClick != null) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = stringResource(R.string.cd_open_league_season),
                  tint = tokens.textTertiary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            if (index < rows.lastIndex) {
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

    if (hasRecentForm) {
      item(key = "recent_form_in_details") {
        RecentFormComparisonCard(
          homeId = match.homeTeam.id,
          homeName = match.homeTeam.arabicName,
          homeLogoUrl = match.homeTeam.logoUrl,
          awayId = match.awayTeam.id,
          awayName = match.awayTeam.arabicName,
          awayLogoUrl = match.awayTeam.logoUrl,
          leagueSlug = match.leagueSlug,
          homeFormString = data.homeFormString,
          awayFormString = data.awayFormString,
          homeGames = data.homeRecentGames,
          awayGames = data.awayRecentGames,
          onTeamClick = onTeamClick,
        )
      }
    }
  }
}

@Composable
fun RecentFormComparisonCard(
  homeId: String,
  homeName: String,
  homeLogoUrl: String?,
  awayId: String,
  awayName: String,
  awayLogoUrl: String?,
  leagueSlug: String,
  homeFormString: String?,
  awayFormString: String?,
  homeGames: List<RecentMatchResult>,
  awayGames: List<RecentMatchResult>,
  onTeamClick: (teamId: String, teamName: String, teamLogoUrl: String?, leagueSlug: String) -> Unit = { _, _, _, _ -> },
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current

  Surface(
    shape = RoundedCornerShape(MalaebRadius.lg),
    color = tokens.surface,
    modifier = modifier
      .fillMaxWidth()
      .testTag("recent_form_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(MalaebSpacing.md),
    ) {
      Text(
        text = stringResource(R.string.recent_form_title),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = tokens.textPrimary,
      )
      Spacer(modifier = Modifier.height(MalaebSpacing.sm))

      if (homeGames.isNotEmpty() || !homeFormString.isNullOrBlank()) {
        TeamRecentFormSection(
          teamName = homeName,
          accentColor = tokens.brandAccent,
          formString = homeFormString,
          games = homeGames,
          onHeaderClick = { onTeamClick(homeId, homeName, homeLogoUrl, leagueSlug) },
          onOpponentClick = { oppId, oppName, oppLogo ->
            onTeamClick(oppId, oppName, oppLogo, leagueSlug)
          },
        )
      }

      if ((homeGames.isNotEmpty() || !homeFormString.isNullOrBlank()) &&
        (awayGames.isNotEmpty() || !awayFormString.isNullOrBlank())
      ) {
        HorizontalDivider(
          thickness = 0.5.dp,
          color = tokens.divider,
          modifier = Modifier.padding(vertical = MalaebSpacing.sm),
        )
      }

      if (awayGames.isNotEmpty() || !awayFormString.isNullOrBlank()) {
        TeamRecentFormSection(
          teamName = awayName,
          accentColor = tokens.awayAccent,
          formString = awayFormString,
          games = awayGames,
          onHeaderClick = { onTeamClick(awayId, awayName, awayLogoUrl, leagueSlug) },
          onOpponentClick = { oppId, oppName, oppLogo ->
            onTeamClick(oppId, oppName, oppLogo, leagueSlug)
          },
        )
      }
    }
  }
}

@Composable
private fun TeamRecentFormSection(
  teamName: String,
  accentColor: Color,
  formString: String?,
  games: List<RecentMatchResult>,
  onHeaderClick: () -> Unit,
  onOpponentClick: (teamId: String, teamName: String, teamLogoUrl: String?) -> Unit,
) {
  val tokens = LocalMalaebColors.current
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .weight(1f)
          .clip(RoundedCornerShape(MalaebRadius.sm))
          .clickable(role = Role.Button, onClick = onHeaderClick)
          .padding(vertical = 4.dp, horizontal = 2.dp),
      ) {
        Box(
          modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(accentColor),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = teamName,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = tokens.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      val formChars = formString?.uppercase()?.filter { it in setOf('W', 'D', 'L') }.orEmpty()
      if (formChars.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
          formChars.take(5).forEach { code ->
            ResultLetterBadge(resultCode = code.toString())
          }
        }
      }
    }

    if (games.isNotEmpty()) {
      Spacer(modifier = Modifier.height(4.dp))
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        games.forEach { game ->
          val oppId = game.opponentId?.takeIf { it.isNotBlank() }
          val rowModifier = if (oppId != null) {
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(MalaebRadius.sm))
              .clickable(role = Role.Button) {
                onOpponentClick(oppId, game.opponentArabicName, game.opponentLogoUrl)
              }
              .padding(vertical = 4.dp, horizontal = 2.dp)
          } else {
            Modifier
              .fillMaxWidth()
              .padding(vertical = 4.dp, horizontal = 2.dp)
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = rowModifier,
          ) {
            TeamCrest(
              logoUrl = game.opponentLogoUrl,
              fallbackCode = "",
              contentDescription = game.opponentArabicName,
              teamId = game.opponentId,
              size = 18.dp,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = game.opponentArabicName,
              style = MaterialTheme.typography.bodySmall,
              color = tokens.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            if (game.dateLabel.isNotBlank()) {
              CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                  text = game.dateLabel,
                  style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(fontSize = 10.sp),
                  color = tokens.textTertiary,
                )
              }
              Spacer(modifier = Modifier.width(6.dp))
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
              Text(
                text = game.score,
                style = MaterialTheme.typography.labelSmall.tabularNumeric().copy(
                  fontWeight = FontWeight.Bold,
                ),
                color = tokens.textPrimary,
              )
            }
            Spacer(modifier = Modifier.width(6.dp))
            ResultLetterBadge(resultCode = game.resultCode)
          }
        }
      }
    }
  }
}

@Composable
private fun ResultLetterBadge(resultCode: String) {
  val tokens = LocalMalaebColors.current
  val (label, bg, fg) = when (resultCode.uppercase()) {
    "W" -> Triple(stringResource(R.string.form_win_short), tokens.winSubtle, tokens.winAccent)
    "D" -> Triple(stringResource(R.string.form_draw_short), tokens.drawSubtle, tokens.drawAccent)
    "L" -> Triple(stringResource(R.string.form_loss_short), tokens.liveSubtle, tokens.liveAccent)
    else -> Triple("-", tokens.surfaceElevated, tokens.textTertiary)
  }
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .size(18.dp)
      .clip(CircleShape)
      .background(bg),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
      ),
      color = fg,
    )
  }
}
