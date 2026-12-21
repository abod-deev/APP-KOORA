package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MilitaryTech
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalMalaebColors
import com.example.ui.theme.MalaebRadius
import com.example.ui.theme.MalaebSpacing

@Composable
fun CompetitionScreen(
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(tokens.canvas)
      .testTag("competition_screen"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(tokens.canvas)
        .statusBarsPadding(),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = MalaebSpacing.lg, vertical = MalaebSpacing.sm),
      ) {
        Text(
          text = stringResource(R.string.nav_competition),
          style = MaterialTheme.typography.headlineMedium,
          color = tokens.textPrimary,
        )
        Text(
          text = stringResource(R.string.competition_badge_next_release),
          style = MaterialTheme.typography.bodySmall,
          color = tokens.tealAccent,
        )
      }
      HorizontalDivider(thickness = 0.5.dp, color = tokens.divider)
    }

    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .drawBehind {
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(
                tokens.brandAccent.copy(alpha = if (tokens.isDark) 0.14f else 0.08f),
                Color.Transparent,
              ),
              center = Offset(size.width * 0.5f, size.height * 0.42f),
              radius = size.minDimension * 0.48f,
            ),
          )
        }
        .padding(MalaebSpacing.xl),
    ) {
      Surface(
        shape = RoundedCornerShape(MalaebRadius.lg),
        color = tokens.surface,
        modifier = Modifier.widthIn(max = 440.dp),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(MalaebSpacing.sm),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MalaebSpacing.xl, vertical = 28.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(64.dp)
              .clip(CircleShape)
              .background(tokens.brandSubtle),
          ) {
            Icon(
              imageVector = Icons.Outlined.MilitaryTech,
              contentDescription = stringResource(R.string.nav_competition),
              tint = tokens.brandAccent,
              modifier = Modifier.size(32.dp),
            )
          }

          Spacer(modifier = Modifier.height(4.dp))

          Surface(
            shape = RoundedCornerShape(MalaebRadius.pill),
            color = tokens.goldSubtle,
          ) {
            Text(
              text = stringResource(R.string.competition_badge_next_release),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = tokens.goldAccent,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
          }

          Text(
            text = stringResource(R.string.competition_coming_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = tokens.textPrimary,
            textAlign = TextAlign.Center,
          )

          Text(
            text = stringResource(R.string.competition_coming_desc),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}
