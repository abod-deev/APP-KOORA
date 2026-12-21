package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalMalaebColors
import com.example.ui.theme.MalaebRadius

@Composable
fun OfflineGateScreen(
  isChecking: Boolean,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalMalaebColors.current

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxSize()
      .background(tokens.canvas)
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(horizontal = 24.dp, vertical = 24.dp)
      .testTag("offline_gate_screen"),
  ) {
    Card(
      shape = RoundedCornerShape(MalaebRadius.lg),
      colors = CardDefaults.cardColors(containerColor = tokens.surface),
      border = BorderStroke(0.75.dp, tokens.divider),
      elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 460.dp),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 32.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(tokens.liveSubtle),
        ) {
          Icon(
            imageVector = Icons.Filled.WifiOff,
            contentDescription = stringResource(R.string.offline_gate_title),
            tint = tokens.liveAccent,
            modifier = Modifier.size(34.dp),
          )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
          text = stringResource(R.string.offline_gate_title),
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          color = tokens.textPrimary,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
          text = stringResource(R.string.offline_gate_desc),
          style = MaterialTheme.typography.bodyMedium,
          color = tokens.textSecondary,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
          onClick = onRetry,
          enabled = !isChecking,
          shape = RoundedCornerShape(MalaebRadius.md),
          colors = ButtonDefaults.buttonColors(
            containerColor = tokens.brandAccent,
            contentColor = Color.White,
            disabledContainerColor = tokens.brandAccent.copy(alpha = 0.65f),
            disabledContentColor = Color.White,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("offline_retry_button"),
        ) {
          if (isChecking) {
            CircularProgressIndicator(
              strokeWidth = 2.dp,
              color = Color.White,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.offline_gate_checking),
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
          } else {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.offline_gate_retry),
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
          }
        }
      }
    }
  }
}
