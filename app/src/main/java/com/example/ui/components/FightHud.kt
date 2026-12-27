package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CardBorder
import com.example.ui.theme.EmberGold
import com.example.ui.theme.EnergyReadyGlow
import com.example.ui.theme.HealthEnemyEnd
import com.example.ui.theme.HealthEnemyStart
import com.example.ui.theme.HealthPlayerEnd
import com.example.ui.theme.HealthPlayerStart
import com.example.ui.theme.HealthTrail
import com.example.ui.theme.IvoryInk
import com.example.ui.theme.JadeMist
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SunburstAmber

data class HudSnapshot(
  val playerHp: Float,
  val playerGhostHp: Float,
  val playerMaxHp: Float,
  val playerEnergy: Float,
  val enemyHp: Float,
  val enemyGhostHp: Float,
  val enemyMaxHp: Float,
  val enemyEnergy: Float,
  val enemyName: String,
  val enemySashColorHex: Long,
  val timerSeconds: Int,
  val playerRoundsWon: Int,
  val enemyRoundsWon: Int,
  val roundsToWin: Int,
  val taskLabel: String,
  val taskProgress: String,
  val taskDone: Boolean,
  val comboCount: Int,
)

@Composable
fun FightHud(
  hud: HudSnapshot,
  soundEnabled: Boolean,
  onToggleSound: () -> Unit,
  onPause: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val safePadding = rememberSafeScreenPadding(
    minHorizontal = 16.dp,
    minTop = 10.dp,
    minBottom = 0.dp,
  )
  val layoutDirection = LocalLayoutDirection.current

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(
        start = safePadding.calculateStartPadding(layoutDirection),
        top = safePadding.calculateTopPadding(),
        end = safePadding.calculateEndPadding(layoutDirection),
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Player health & energy cluster
      FighterBarCluster(
        name = stringResource(R.string.label_player_name),
        hpFraction = (hud.playerHp / hud.playerMaxHp).coerceIn(0f, 1f),
        ghostFraction = (hud.playerGhostHp / hud.playerMaxHp).coerceIn(0f, 1f),
        energyFraction = (hud.playerEnergy / 100f).coerceIn(0f, 1f),
        roundsWon = hud.playerRoundsWon,
        roundsToWin = hud.roundsToWin,
        alignEnd = true,
        hpBrush = Brush.horizontalGradient(listOf(HealthPlayerStart, HealthPlayerEnd)),
        accentColor = EmberGold,
        modifier = Modifier.weight(1f),
      )

      // Center timer emblem
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xDD140E18))
            .border(
              width = 2.dp,
              color = if (hud.timerSeconds <= 10) Color(0xFFFF5C57) else EmberGold.copy(alpha = 0.8f),
              shape = RoundedCornerShape(14.dp),
            ),
        ) {
          Text(
            text = hud.timerSeconds.toString().padStart(2, '0'),
            style = MaterialTheme.typography.headlineMedium.copy(
              fontSize = 24.sp,
              letterSpacing = 1.sp,
            ),
            color = if (hud.timerSeconds <= 10) Color(0xFFFF6B57) else SunburstAmber,
          )
        }
      }

      // Enemy health & energy cluster
      FighterBarCluster(
        name = hud.enemyName,
        hpFraction = (hud.enemyHp / hud.enemyMaxHp).coerceIn(0f, 1f),
        ghostFraction = (hud.enemyGhostHp / hud.enemyMaxHp).coerceIn(0f, 1f),
        energyFraction = (hud.enemyEnergy / 100f).coerceIn(0f, 1f),
        roundsWon = hud.enemyRoundsWon,
        roundsToWin = hud.roundsToWin,
        alignEnd = false,
        hpBrush = Brush.horizontalGradient(listOf(HealthEnemyEnd, HealthEnemyStart)),
        accentColor = Color(hud.enemySashColorHex),
        modifier = Modifier.weight(1f),
      )
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Sub-row: Sound toggle (left), Stage task pill (center), Pause button (right)
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      IconButton(
        onClick = onToggleSound,
        modifier = Modifier
          .sizeIn(minWidth = 52.dp, minHeight = 52.dp)
          .testTag("hud_sound_button")
          .clip(CircleShape)
          .background(Color(0x88120D16)),
      ) {
        Icon(
          imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
          contentDescription = stringResource(if (soundEnabled) R.string.label_sound_on else R.string.label_sound_off),
          tint = IvoryInk,
          modifier = Modifier.size(24.dp),
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
          .clip(RoundedCornerShape(999.dp))
          .background(Color(0xAA16101C))
          .border(
            1.dp,
            if (hud.taskDone) JadeMist.copy(alpha = 0.85f) else CardBorder.copy(alpha = 0.85f),
            RoundedCornerShape(999.dp),
          )
          .padding(horizontal = 12.dp, vertical = 4.dp),
      ) {
        Icon(
          imageVector = if (hud.taskDone) Icons.Default.CheckCircle else Icons.Default.Star,
          contentDescription = null,
          tint = if (hud.taskDone) JadeMist else SunburstAmber,
          modifier = Modifier.size(14.dp),
        )
        Text(
          text = "${hud.taskLabel} • ${hud.taskProgress}",
          style = MaterialTheme.typography.labelSmall,
          color = if (hud.taskDone) JadeMist else IvoryInk,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      IconButton(
        onClick = onPause,
        modifier = Modifier
          .sizeIn(minWidth = 52.dp, minHeight = 52.dp)
          .testTag("hud_pause_button")
          .clip(CircleShape)
          .background(Color(0x88120D16)),
      ) {
        Icon(
          imageVector = Icons.Default.Pause,
          contentDescription = stringResource(R.string.label_pause),
          tint = IvoryInk,
          modifier = Modifier.size(26.dp),
        )
      }
    }
  }
}

@Composable
private fun FighterBarCluster(
  name: String,
  hpFraction: Float,
  ghostFraction: Float,
  energyFraction: Float,
  roundsWon: Int,
  roundsToWin: Int,
  alignEnd: Boolean,
  hpBrush: Brush,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (alignEnd) {
        RoundDots(won = roundsWon, total = roundsToWin, color = accentColor)
        Text(
          text = name,
          style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, letterSpacing = 1.8.sp),
          color = IvoryInk,
          maxLines = 1,
        )
      } else {
        Text(
          text = name,
          style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, letterSpacing = 1.8.sp),
          color = IvoryInk,
          maxLines = 1,
        )
        RoundDots(won = roundsWon, total = roundsToWin, color = accentColor)
      }
    }

    Spacer(modifier = Modifier.height(4.dp))

    // Health bar with ghost damage trail
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(16.dp)
        .clip(RoundedCornerShape(6.dp))
        .background(Color(0xCC120D16))
        .border(1.2.dp, Color(0xAA4D3F57), RoundedCornerShape(6.dp)),
      contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth(ghostFraction)
          .fillMaxHeight()
          .background(HealthTrail.copy(alpha = 0.72f)),
      )
      Box(
        modifier = Modifier
          .fillMaxWidth(hpFraction)
          .fillMaxHeight()
          .background(hpBrush),
      )
    }

    Spacer(modifier = Modifier.height(4.dp))

    // Energy / Special bar
    val isReady = energyFraction >= 1f
    Box(
      modifier = Modifier
        .fillMaxWidth(0.72f)
        .height(7.dp)
        .clip(RoundedCornerShape(999.dp))
        .background(Color(0xCC120D16))
        .border(
          0.8.dp,
          if (isReady) EnergyReadyGlow else CardBorder.copy(alpha = 0.7f),
          RoundedCornerShape(999.dp),
        ),
      contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth(energyFraction)
          .fillMaxHeight()
          .background(
            if (isReady) EnergyReadyGlow else accentColor.copy(alpha = 0.85f),
          ),
      )
    }
  }
}

@Composable
private fun RoundDots(won: Int, total: Int, color: Color) {
  Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    for (i in 0 until total) {
      val filled = i < won
      Box(
        modifier = Modifier
          .size(10.dp)
          .clip(CircleShape)
          .background(if (filled) color else ObsidianVoid.copy(alpha = 0.7f))
          .border(1.2.dp, if (filled) SunburstAmber else CardBorder, CircleShape),
      )
    }
  }
}
