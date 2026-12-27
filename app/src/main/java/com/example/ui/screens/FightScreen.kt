package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.StageCatalog
import com.example.game.ArenaCanvas
import com.example.game.ControlInput
import com.example.game.FighterEngine
import com.example.game.MatchPhase
import com.example.game.MatchResult
import com.example.game.SoundEvent
import com.example.ui.components.FightHud
import com.example.ui.components.FightTouchControls
import com.example.ui.components.HudSnapshot
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonBlade
import com.example.ui.theme.EmberGold
import com.example.ui.theme.IvoryInk
import com.example.ui.theme.JadeMist
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SunburstAmber
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sin

@Composable
fun FightScreen(
  stageId: Int,
  soundEnabled: Boolean,
  onSoundEvent: (SoundEvent) -> Unit,
  onToggleSound: () -> Unit,
  onMatchFinished: (MatchResult) -> Unit,
  onNextStage: (Int) -> Unit,
  onOpenStageSelect: () -> Unit,
  onReturnTitle: () -> Unit,
) {
  val stage = remember(stageId) { StageCatalog.byId(stageId) }
  val engine = remember(stageId) { FighterEngine(stage = stage, onSound = onSoundEvent) }

  var isPaused by remember { mutableStateOf(false) }
  var resultReported by remember(stageId) { mutableStateOf(false) }
  var matchResult by remember(stageId) { mutableStateOf<MatchResult?>(null) }

  // Held touch flags (no recomposition jitter needed)
  val moveLeft = remember { AtomicBoolean(false) }
  val moveRight = remember { AtomicBoolean(false) }
  val crouch = remember { AtomicBoolean(false) }
  val block = remember { AtomicBoolean(false) }
  // Edge-triggered taps
  val jumpTap = remember { AtomicBoolean(false) }
  val punchTap = remember { AtomicBoolean(false) }
  val kickTap = remember { AtomicBoolean(false) }
  val specialTap = remember { AtomicBoolean(false) }

  var frameTick by remember { mutableLongStateOf(0L) }
  var ambientTime by remember { mutableFloatStateOf(0f) }
  var bannerText by remember(stageId) { mutableStateOf(engine.bannerText) }
  var hudSnapshot by remember(stageId) { mutableStateOf(snapshotFrom(engine)) }
  var shakeOffset by remember { mutableStateOf(Offset.Zero) }

  BackHandler {
    if (matchResult != null) {
      onOpenStageSelect()
    } else {
      isPaused = !isPaused
    }
  }

  // Locked 60fps Choreographer-synced game loop
  LaunchedEffect(stageId, isPaused) {
    var lastNanos = 0L
    while (!isPaused) {
      withFrameNanos { nanos ->
        if (lastNanos != 0L) {
          val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
          ambientTime += dt

          val input = ControlInput(
            moveLeft = moveLeft.get(),
            moveRight = moveRight.get(),
            crouch = crouch.get(),
            block = block.get(),
            jumpPressed = jumpTap.getAndSet(false),
            punchPressed = punchTap.getAndSet(false),
            kickPressed = kickTap.getAndSet(false),
            specialPressed = specialTap.getAndSet(false),
          )
          engine.step(dt, input)

          shakeOffset = if (engine.shakeTimer > 0f) {
            Offset(
              x = sin(ambientTime * 95f) * engine.shakeIntensity,
              y = sin(ambientTime * 112f + 1.3f) * engine.shakeIntensity * 0.65f,
            )
          } else {
            Offset.Zero
          }

          bannerText = engine.bannerText
          hudSnapshot = snapshotFrom(engine)
          frameTick++

          if (engine.phase == MatchPhase.MATCH_OVER && !resultReported) {
            resultReported = true
            val res = engine.matchResult
            if (res != null) {
              matchResult = res
              onMatchFinished(res)
            }
          }
        }
        lastNanos = nanos
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    ArenaCanvas(
      arena = stage.arena,
      player = engine.player,
      enemy = engine.enemy,
      enemyHeadgear = stage.headgear,
      enemySashColorHex = stage.sashColorHex,
      particles = engine.particles,
      rings = engine.rings,
      swingArcs = engine.swingArcs,
      floatingTexts = engine.floatingTexts,
      shakeOffset = shakeOffset,
      ambientTime = ambientTime,
      frameTick = frameTick,
    )

    // Top fighting HUD
    FightHud(
      hud = hudSnapshot,
      soundEnabled = soundEnabled,
      onToggleSound = onToggleSound,
      onPause = { if (matchResult == null) isPaused = true },
      modifier = Modifier.align(Alignment.TopCenter),
    )

    // Dramatic center Round / Fight / KO banner
    AnimatedVisibility(
      visible = bannerText.isNotEmpty() && matchResult == null && !isPaused,
      enter = fadeIn() + scaleIn(initialScale = 0.72f),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.Center),
    ) {
      Text(
        text = bannerText,
        style = MaterialTheme.typography.displayLarge.copy(
          fontSize = if (bannerText == "FIGHT!" || bannerText == "K.O.!") 56.sp else 44.sp,
          letterSpacing = 6.sp,
        ),
        color = when (bannerText) {
          "FIGHT!" -> SunburstAmber
          "K.O.!", "DOUBLE K.O." -> CrimsonBlade
          else -> IvoryInk
        },
        modifier = Modifier
          .clip(RoundedCornerShape(16.dp))
          .background(Color(0x660D0910))
          .padding(horizontal = 24.dp, vertical = 8.dp),
      )
    }

    // Bottom multi-touch controls (hidden during result modal)
    if (matchResult == null) {
      FightTouchControls(
        specialReady = hudSnapshot.playerEnergy >= FighterEngine.MAX_ENERGY,
        onMoveLeftChange = { moveLeft.set(it) },
        onMoveRightChange = { moveRight.set(it) },
        onCrouchChange = { crouch.set(it) },
        onBlockChange = { block.set(it) },
        onJump = { jumpTap.set(true) },
        onPunch = { punchTap.set(true) },
        onKick = { kickTap.set(true) },
        onSpecial = { specialTap.set(true) },
        modifier = Modifier.align(Alignment.BottomCenter),
      )
    }

    // Pause Overlay
    if (isPaused && matchResult == null) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .fillMaxSize()
          .background(Color(0xB80A070D)),
      ) {
        Column(
          modifier = Modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CharcoalSurface)
            .border(1.5.dp, EmberGold.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = stringResource(R.string.label_paused),
            style = MaterialTheme.typography.headlineMedium,
            color = SunburstAmber,
          )
          Button(
            onClick = { isPaused = false },
            colors = ButtonDefaults.buttonColors(containerColor = EmberGold, contentColor = ObsidianVoid),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("pause_resume_button"),
          ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.btn_resume), style = MaterialTheme.typography.labelLarge)
          }
          OutlinedButton(
            onClick = {
              moveLeft.set(false); moveRight.set(false); crouch.set(false); block.set(false)
              engine.resetMatch(stage)
              resultReported = false
              matchResult = null
              isPaused = false
            },
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("pause_retry_button"),
          ) {
            Icon(Icons.Default.Refresh, contentDescription = null, tint = IvoryInk)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.btn_retry), color = IvoryInk)
          }
          OutlinedButton(
            onClick = onOpenStageSelect,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("pause_stages_button"),
          ) {
            Text(stringResource(R.string.btn_stage_select), color = MutedAsh)
          }
          OutlinedButton(
            onClick = onReturnTitle,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("pause_home_button"),
          ) {
            Text(stringResource(R.string.btn_home), color = MutedAsh)
          }
        }
      }
    }

    // Match Result Overlay (Victory / Defeat / Draw)
    matchResult?.let { result ->
      ResultOverlay(
        result = result,
        hasNextStage = result.playerWon && result.stageId < StageCatalog.stages.size,
        onNextStage = { onNextStage(result.stageId + 1) },
        onRetry = {
          moveLeft.set(false); moveRight.set(false); crouch.set(false); block.set(false)
          engine.resetMatch(stage)
          resultReported = false
          matchResult = null
          bannerText = engine.bannerText
          hudSnapshot = snapshotFrom(engine)
        },
        onStageSelect = onOpenStageSelect,
      )
    }
  }
}

@Composable
private fun ResultOverlay(
  result: MatchResult,
  hasNextStage: Boolean,
  onNextStage: () -> Unit,
  onRetry: () -> Unit,
  onStageSelect: () -> Unit,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xC209060C)),
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 420.dp)
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(CharcoalSurface)
        .border(
          width = 2.dp,
          color = if (result.playerWon) EmberGold else CrimsonBlade,
          shape = RoundedCornerShape(22.dp),
        )
        .padding(22.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = when {
          result.playerWon -> stringResource(R.string.label_victory)
          result.isDraw -> stringResource(R.string.label_draw)
          else -> stringResource(R.string.label_defeat)
        },
        style = MaterialTheme.typography.displayMedium,
        color = if (result.playerWon) SunburstAmber else CrimsonBlade,
      )

      // Star rating
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (i in 1..3) {
          val earned = i <= result.starsEarned
          Icon(
            imageVector = if (earned) Icons.Default.Star else Icons.Outlined.StarOutline,
            contentDescription = stringResource(if (earned) R.string.cd_star_earned else R.string.cd_star_empty),
            tint = if (earned) SunburstAmber else CardBorder,
            modifier = Modifier.size(34.dp),
          )
        }
      }

      // Stage Task pill
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(Color(0xFF1F1926))
          .border(1.dp, if (result.taskCompleted) JadeMist.copy(alpha = 0.7f) else CardBorder, RoundedCornerShape(12.dp))
          .padding(horizontal = 12.dp, vertical = 8.dp),
      ) {
        Icon(
          imageVector = if (result.taskCompleted) Icons.Default.CheckCircle else Icons.Default.Close,
          contentDescription = null,
          tint = if (result.taskCompleted) JadeMist else MutedAsh,
          modifier = Modifier.size(18.dp),
        )
        Column {
          Text(
            text = stringResource(if (result.taskCompleted) R.string.label_task_done else R.string.label_task_missed),
            style = MaterialTheme.typography.labelSmall,
            color = if (result.taskCompleted) JadeMist else MutedAsh,
          )
          Text(
            text = result.taskDescription,
            style = MaterialTheme.typography.bodyMedium,
            color = IvoryInk,
          )
        }
      }

      // Compact stats row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        ResultStat(stringResource(R.string.label_best_combo), "${result.bestCombo}x")
        ResultStat(stringResource(R.string.label_time_taken), "${result.clearTimeSeconds.toInt()}s")
        ResultStat(stringResource(R.string.label_hp_left), "${result.remainingHpPercent}%")
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onStageSelect,
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("result_stages_button"),
        ) {
          Text(stringResource(R.string.btn_stages), color = IvoryInk)
        }
        Button(
          onClick = if (hasNextStage) onNextStage else onRetry,
          colors = ButtonDefaults.buttonColors(containerColor = EmberGold, contentColor = ObsidianVoid),
          modifier = Modifier
            .weight(1.3f)
            .height(48.dp)
            .testTag(if (hasNextStage) "result_next_button" else "result_retry_button"),
        ) {
          Text(
            text = stringResource(if (hasNextStage) R.string.btn_next_stage else R.string.btn_retry),
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
          )
        }
      }
    }
  }
}

@Composable
private fun ResultStat(label: String, value: String) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(text = value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SunburstAmber)
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedAsh)
  }
}

private fun snapshotFrom(engine: FighterEngine): HudSnapshot = HudSnapshot(
  playerHp = engine.player.hp,
  playerGhostHp = engine.player.ghostHp,
  playerMaxHp = engine.player.maxHp,
  playerEnergy = engine.player.energy,
  enemyHp = engine.enemy.hp,
  enemyGhostHp = engine.enemy.ghostHp,
  enemyMaxHp = engine.enemy.maxHp,
  enemyEnergy = engine.enemy.energy,
  enemyName = engine.stage.opponentName,
  enemySashColorHex = engine.stage.sashColorHex,
  timerSeconds = engine.roundTimer.toInt().coerceAtLeast(0),
  playerRoundsWon = engine.playerRoundsWon,
  enemyRoundsWon = engine.enemyRoundsWon,
  roundsToWin = engine.stage.roundsToWin,
  taskLabel = engine.stage.task.description,
  taskProgress = engine.liveTaskProgressLabel(),
  taskDone = engine.isTaskSatisfied(),
  comboCount = engine.player.comboCount,
)
