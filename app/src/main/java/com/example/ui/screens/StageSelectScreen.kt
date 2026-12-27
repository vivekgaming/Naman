package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SaveData
import com.example.data.StageCatalog
import com.example.data.StageConfig
import com.example.ui.components.rememberSafeScreenPadding
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonBlade
import com.example.ui.theme.EmberGold
import com.example.ui.theme.IvoryInk
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SunburstAmber

@Composable
fun StageSelectScreen(
  saveData: SaveData,
  showResetConfirm: Boolean,
  onBack: () -> Unit,
  onSelectStage: (Int) -> Unit,
  onRequestReset: () -> Unit,
  onConfirmReset: () -> Unit,
  onCancelReset: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val layoutDirection = LocalLayoutDirection.current
  val safePadding = rememberSafeScreenPadding(minHorizontal = 18.dp, minTop = 12.dp, minBottom = 12.dp)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(Color(0xFF1A111B), ObsidianVoid, Color(0xFF0A070C)),
        ),
      ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(
          top = safePadding.calculateTopPadding(),
          bottom = safePadding.calculateBottomPadding(),
        ),
    ) {
      // Header bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(
            start = safePadding.calculateStartPadding(layoutDirection),
            end = safePadding.calculateEndPadding(layoutDirection),
          ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          IconButton(
            onClick = onBack,
            modifier = Modifier
              .sizeIn(minWidth = 52.dp, minHeight = 52.dp)
              .testTag("stages_back_button")
              .clip(CircleShape)
              .background(Color(0xFF211A28)),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
              tint = IvoryInk,
              modifier = Modifier.size(24.dp),
            )
          }
          Text(
            text = stringResource(R.string.btn_stages),
            style = MaterialTheme.typography.headlineMedium,
            color = IvoryInk,
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
              .clip(RoundedCornerShape(999.dp))
              .background(Color(0xFF211A28))
              .border(1.dp, EmberGold.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
              .padding(horizontal = 12.dp, vertical = 6.dp),
          ) {
            Icon(Icons.Default.Star, contentDescription = null, tint = SunburstAmber, modifier = Modifier.size(16.dp))
            Text(
              text = stringResource(R.string.label_stage_progress, saveData.totalStars, saveData.maxStars),
              style = MaterialTheme.typography.labelSmall,
              color = SunburstAmber,
            )
          }
          IconButton(
            onClick = onRequestReset,
            modifier = Modifier
              .sizeIn(minWidth = 52.dp, minHeight = 52.dp)
              .testTag("stages_reset_button")
              .clip(CircleShape)
              .background(Color(0xFF211A28)),
          ) {
            Icon(
              imageVector = Icons.Default.RestartAlt,
              contentDescription = stringResource(R.string.btn_reset_save),
              tint = MutedAsh,
              modifier = Modifier.size(24.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Stage carousel
      LazyRow(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        contentPadding = PaddingValues(
          start = safePadding.calculateStartPadding(layoutDirection) + 6.dp,
          end = safePadding.calculateEndPadding(layoutDirection) + 6.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        items(StageCatalog.stages, key = { it.id }) { stage ->
          val unlocked = stage.id <= saveData.highestUnlockedStage
          val stars = saveData.starsByStage[stage.id] ?: 0
          StageCard(
            stage = stage,
            unlocked = unlocked,
            starsEarned = stars,
            onClick = { if (unlocked) onSelectStage(stage.id) },
          )
        }
      }
    }

    if (showResetConfirm) {
      AlertDialog(
        onDismissRequest = onCancelReset,
        containerColor = CharcoalSurface,
        title = {
          Text(
            text = stringResource(R.string.confirm_reset_title),
            style = MaterialTheme.typography.titleMedium,
            color = IvoryInk,
          )
        },
        text = {
          Text(
            text = stringResource(R.string.confirm_reset_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MutedAsh,
          )
        },
        confirmButton = {
          Button(
            onClick = onConfirmReset,
            colors = ButtonDefaults.buttonColors(containerColor = CrimsonBlade, contentColor = IvoryInk),
            modifier = Modifier.testTag("confirm_reset_button"),
          ) {
            Text(stringResource(R.string.btn_reset_save))
          }
        },
        dismissButton = {
          TextButton(onClick = onCancelReset) {
            Text(stringResource(R.string.btn_cancel), color = MutedAsh)
          }
        },
      )
    }
  }
}

@Composable
private fun StageCard(
  stage: StageConfig,
  unlocked: Boolean,
  starsEarned: Int,
  onClick: () -> Unit,
) {
  val accent = Color(stage.sashColorHex)
  val previewPainter = if (LocalInspectionMode.current) painterResource(stage.arena.backgroundRes) else null

  Column(
    modifier = Modifier
      .width(232.dp)
      .clip(RoundedCornerShape(18.dp))
      .background(CharcoalSurface)
      .border(
        width = if (unlocked) 1.5.dp else 1.dp,
        color = if (unlocked) accent.copy(alpha = 0.7f) else CardBorder.copy(alpha = 0.5f),
        shape = RoundedCornerShape(18.dp),
      )
      .alpha(if (unlocked) 1f else 0.58f)
      .clickable(enabled = unlocked, onClick = onClick)
      .testTag("stage_card_${stage.id}"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(16f / 9f),
    ) {
      AsyncImage(
        model = stage.arena.backgroundRes,
        contentDescription = stringResource(R.string.cd_arena_backdrop),
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(Color(0x33000000), Color(0xBB100C14)),
            ),
          ),
      )
      Text(
        text = "STAGE ${stage.id}",
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
        color = accent,
        modifier = Modifier
          .align(Alignment.TopStart)
          .padding(10.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(Color(0xAA0E0A12))
          .padding(horizontal = 8.dp, vertical = 3.dp),
      )
      if (!unlocked) {
        Icon(
          imageVector = Icons.Default.Lock,
          contentDescription = stringResource(R.string.cd_stage_locked),
          tint = IvoryInk.copy(alpha = 0.9f),
          modifier = Modifier
            .align(Alignment.Center)
            .size(32.dp),
        )
      }
      Row(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        for (i in 1..3) {
          val earned = i <= starsEarned
          Icon(
            imageVector = if (earned) Icons.Default.Star else Icons.Outlined.StarOutline,
            contentDescription = stringResource(if (earned) R.string.cd_star_earned else R.string.cd_star_empty),
            tint = if (earned) SunburstAmber else MutedAsh.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = "${stage.opponentName} — ${stage.opponentTitle}",
        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
        color = IvoryInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = stage.name,
        style = MaterialTheme.typography.labelSmall,
        color = accent,
        maxLines = 1,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = "Task: ${stage.task.description}",
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
        color = MutedAsh,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
