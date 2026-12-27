package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ArenaTheme
import com.example.data.HeadgearStyle
import com.example.data.SaveData
import com.example.data.StageCatalog
import com.example.game.ArenaBounds
import com.example.game.ArenaCanvas
import com.example.game.FighterAction
import com.example.game.FighterState
import com.example.game.ScarfNode
import com.example.ui.components.rememberSafeScreenPadding
import com.example.ui.theme.CardBorder
import com.example.ui.theme.EmberGold
import com.example.ui.theme.IvoryInk
import com.example.ui.theme.JadeMist
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SunburstAmber
import kotlin.math.sin

@Composable
fun TitleScreen(
  saveData: SaveData,
  integrityWarning: Boolean,
  onPlay: () -> Unit,
  onStages: () -> Unit,
  onToggleSound: () -> Unit,
  onShowGuide: () -> Unit,
  onDismissIntegrityWarning: () -> Unit,
) {
  var ambientTime by remember { mutableFloatStateOf(0f) }
  var frameTick by remember { mutableLongStateOf(0L) }

  // Live idle duel silhouette showcase in the Stone Courtyard at sunset
  val playerPreview = remember {
    FighterState(
      isPlayer = true,
      x = 340f,
      y = ArenaBounds.FLOOR_Y,
      facingRight = true,
      maxHp = 100f,
      hp = 100f,
      ghostHp = 100f,
      action = FighterAction.IDLE,
      scarf = MutableList(6) { i -> ScarfNode(332f - i * 13f, ArenaBounds.FLOOR_Y - 160f) },
    )
  }
  val enemyPreview = remember {
    FighterState(
      isPlayer = false,
      x = 940f,
      y = ArenaBounds.FLOOR_Y,
      facingRight = false,
      maxHp = 100f,
      hp = 100f,
      ghostHp = 100f,
      action = FighterAction.IDLE,
      scarf = MutableList(6) { i -> ScarfNode(948f + i * 13f, ArenaBounds.FLOOR_Y - 160f) },
    )
  }

  LaunchedEffect(Unit) {
    var lastNanos = 0L
    while (true) {
      withFrameNanos { nanos ->
        if (lastNanos != 0L) {
          val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
          ambientTime += dt
          playerPreview.animClock = ambientTime
          enemyPreview.animClock = ambientTime + 1.1f
          for (i in 1 until playerPreview.scarf.size) {
            playerPreview.scarf[i].y = ArenaBounds.FLOOR_Y - 160f + sin(ambientTime * 5f - i * 0.7f) * 8f + i * 3f
            enemyPreview.scarf[i].y = ArenaBounds.FLOOR_Y - 160f + sin(ambientTime * 4.6f - i * 0.7f) * 8f + i * 3f
          }
          frameTick++
        }
        lastNanos = nanos
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    ArenaCanvas(
      arena = ArenaTheme.COURTYARD,
      player = playerPreview,
      enemy = enemyPreview,
      enemyHeadgear = HeadgearStyle.CONICAL_HAT,
      enemySashColorHex = StageCatalog.byId(3).sashColorHex,
      particles = emptyList(),
      rings = emptyList(),
      swingArcs = emptyList(),
      floatingTexts = emptyList(),
      shakeOffset = Offset.Zero,
      ambientTime = ambientTime,
      frameTick = frameTick,
    )

    // Subtle center atmospheric veil so title & CTA stay crisp while arena art fills the screen
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.radialGradient(
            colors = listOf(Color(0x6E120B12), Color(0x1F0D0A10), Color(0x5509070C)),
          ),
        ),
    )

    // Top utility bar kept inside notch & rounded-corner safe areas
    val safePadding = rememberSafeScreenPadding(minHorizontal = 16.dp, minTop = 10.dp, minBottom = 0.dp)
    val layoutDirection = LocalLayoutDirection.current
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(
          start = safePadding.calculateStartPadding(layoutDirection),
          top = safePadding.calculateTopPadding(),
          end = safePadding.calculateEndPadding(layoutDirection),
        ),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StatusChip(Icons.Default.WifiOff, stringResource(R.string.label_offline_badge), MutedAsh)
        StatusChip(Icons.Default.Lock, stringResource(R.string.label_save_protected), JadeMist)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconButton(
          onClick = onShowGuide,
          modifier = Modifier
            .sizeIn(minWidth = 52.dp, minHeight = 52.dp)
            .testTag("title_guide_button")
            .clip(CircleShape)
            .background(Color(0x8816101C)),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
            contentDescription = stringResource(R.string.btn_controls),
            tint = IvoryInk,
            modifier = Modifier.size(24.dp),
          )
        }
        IconButton(
          onClick = onToggleSound,
          modifier = Modifier
            .sizeIn(minWidth = 52.dp, minHeight = 52.dp)
            .testTag("title_sound_button")
            .clip(CircleShape)
            .background(Color(0x8816101C)),
        ) {
          Icon(
            imageVector = if (saveData.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
            contentDescription = stringResource(if (saveData.soundEnabled) R.string.label_sound_on else R.string.label_sound_off),
            tint = IvoryInk,
            modifier = Modifier.size(24.dp),
          )
        }
      }
    }

    // Center bold title + primary actions
    Column(
      modifier = Modifier
        .align(Alignment.Center)
        .padding(bottom = 18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (integrityWarning) {
        Row(
          modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xCC5B1B22))
            .border(1.dp, Color(0xFFFF6B57), RoundedCornerShape(999.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = stringResource(R.string.label_save_reset_notice),
            style = MaterialTheme.typography.labelSmall,
            color = IvoryInk,
          )
          Text(
            text = "OK",
            style = MaterialTheme.typography.labelSmall,
            color = SunburstAmber,
            modifier = Modifier
              .clickable(onClick = onDismissIntegrityWarning)
              .padding(horizontal = 6.dp, vertical = 4.dp)
              .testTag("dismiss_integrity_notice"),
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
      }

      Text(
        text = stringResource(R.string.title_tagline).uppercase(),
        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 6.sp, fontSize = 13.sp),
        color = EmberGold,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.app_name).uppercase(),
        style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp, letterSpacing = 8.sp),
        color = IvoryInk,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Star,
          contentDescription = null,
          tint = SunburstAmber,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = stringResource(R.string.label_stage_progress, saveData.totalStars, saveData.maxStars),
          style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
          color = SunburstAmber,
        )
      }

      Spacer(modifier = Modifier.height(26.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Button(
          onClick = {
            if (integrityWarning) onDismissIntegrityWarning()
            onPlay()
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = EmberGold,
            contentColor = ObsidianVoid,
          ),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .height(56.dp)
            .width(184.dp)
            .testTag("title_play_button"),
        ) {
          Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.btn_play),
            style = MaterialTheme.typography.labelLarge,
          )
        }
        OutlinedButton(
          onClick = {
            if (integrityWarning) onDismissIntegrityWarning()
            onStages()
          },
          shape = RoundedCornerShape(14.dp),
          border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
            brush = Brush.linearGradient(listOf(EmberGold.copy(alpha = 0.7f), CardBorder)),
          ),
          colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color(0x88140E18),
            contentColor = IvoryInk,
          ),
          modifier = Modifier
            .height(56.dp)
            .width(172.dp)
            .testTag("title_stages_button"),
        ) {
          Icon(Icons.Default.ViewCarousel, contentDescription = null, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.btn_stages),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}

@Composable
private fun StatusChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  text: String,
  tint: Color,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
    modifier = Modifier
      .clip(RoundedCornerShape(999.dp))
      .background(Color(0x88120C16))
      .border(1.dp, CardBorder.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
      .padding(horizontal = 10.dp, vertical = 5.dp),
  ) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
    Text(text = text, style = MaterialTheme.typography.labelSmall, color = tint)
  }
}
