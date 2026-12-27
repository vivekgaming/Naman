package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CrimsonBlade
import com.example.ui.theme.EmberGold
import com.example.ui.theme.IvoryInk
import com.example.ui.theme.ShieldTint
import com.example.ui.theme.SunburstAmber

data class TouchControllerState(
  val left: Boolean = false,
  val right: Boolean = false,
  val crouch: Boolean = false,
  val block: Boolean = false,
)

@Composable
fun FightTouchControls(
  specialReady: Boolean,
  onMoveLeftChange: (Boolean) -> Unit,
  onMoveRightChange: (Boolean) -> Unit,
  onCrouchChange: (Boolean) -> Unit,
  onBlockChange: (Boolean) -> Unit,
  onJump: () -> Unit,
  onPunch: () -> Unit,
  onKick: () -> Unit,
  onSpecial: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val pulseTransition = rememberInfiniteTransition(label = "special_pulse")
  val pulseScale by pulseTransition.animateFloat(
    initialValue = 1f,
    targetValue = 1.09f,
    animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
    label = "special_scale",
  )

  val safePadding = rememberSafeScreenPadding(
    minHorizontal = 18.dp,
    minTop = 0.dp,
    minBottom = 14.dp,
  )
  val layoutDirection = LocalLayoutDirection.current

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .padding(
        start = safePadding.calculateStartPadding(layoutDirection),
        end = safePadding.calculateEndPadding(layoutDirection),
        bottom = safePadding.calculateBottomPadding(),
      ),
  ) {
    val compact = maxWidth < 680.dp
    val moveSize = if (compact) 66.dp else 74.dp
    val jumpCrouchSize = if (compact) 58.dp else 66.dp
    val blockSize = if (compact) 60.dp else 68.dp
    val specialSize = if (compact) 66.dp else 74.dp
    val punchSize = if (compact) 68.dp else 76.dp
    val kickSize = if (compact) 74.dp else 82.dp
    val clusterGap = if (compact) 8.dp else 10.dp
    val attackGap = if (compact) 10.dp else 14.dp

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Bottom,
    ) {
      // Left-hand movement cluster: Jump on top, Left / Crouch / Right below
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(clusterGap),
      ) {
        TouchPadButton(
          icon = Icons.Default.KeyboardArrowUp,
          label = null,
          desc = stringResource(R.string.ctrl_jump),
          testTag = "ctrl_jump",
          size = jumpCrouchSize,
          accent = IvoryInk.copy(alpha = 0.85f),
          onPressChange = { pressed -> if (pressed) onJump() },
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(clusterGap),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TouchPadButton(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            label = null,
            desc = stringResource(R.string.ctrl_move_left),
            testTag = "ctrl_move_left",
            size = moveSize,
            accent = IvoryInk.copy(alpha = 0.9f),
            onPressChange = onMoveLeftChange,
          )
          TouchPadButton(
            icon = Icons.Default.KeyboardArrowDown,
            label = null,
            desc = stringResource(R.string.ctrl_crouch),
            testTag = "ctrl_crouch",
            size = jumpCrouchSize,
            accent = IvoryInk.copy(alpha = 0.82f),
            onPressChange = onCrouchChange,
          )
          TouchPadButton(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            label = null,
            desc = stringResource(R.string.ctrl_move_right),
            testTag = "ctrl_move_right",
            size = moveSize,
            accent = IvoryInk.copy(alpha = 0.9f),
            onPressChange = onMoveRightChange,
          )
        }
      }

      // Right-hand combat cluster: Special & Block top arc, Punch & Kick main pair
      Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(clusterGap),
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(attackGap),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TouchPadButton(
            icon = Icons.Default.Shield,
            label = "BLK",
            desc = stringResource(R.string.ctrl_block),
            testTag = "ctrl_block",
            size = blockSize,
            accent = ShieldTint,
            onPressChange = onBlockChange,
          )
          TouchPadButton(
            icon = Icons.Default.Whatshot,
            label = "SP",
            desc = stringResource(R.string.ctrl_special),
            testTag = "ctrl_special",
            size = specialSize,
            accent = if (specialReady) SunburstAmber else Color(0xFF7B7082),
            highlighted = specialReady,
            modifier = if (specialReady) Modifier.scale(pulseScale) else Modifier,
            onPressChange = { pressed -> if (pressed && specialReady) onSpecial() },
          )
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(attackGap),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TouchPadButton(
            icon = Icons.Default.SportsMma,
            label = "PCH",
            desc = stringResource(R.string.ctrl_punch),
            testTag = "ctrl_punch",
            size = punchSize,
            accent = EmberGold,
            onPressChange = { pressed -> if (pressed) onPunch() },
          )
          TouchPadButton(
            icon = Icons.Default.Bolt,
            label = "KCK",
            desc = stringResource(R.string.ctrl_kick),
            testTag = "ctrl_kick",
            size = kickSize,
            accent = CrimsonBlade,
            onPressChange = { pressed -> if (pressed) onKick() },
          )
        }
      }
    }
  }
}

@Composable
private fun TouchPadButton(
  icon: ImageVector,
  label: String?,
  desc: String,
  testTag: String,
  size: Dp,
  accent: Color,
  highlighted: Boolean = false,
  modifier: Modifier = Modifier,
  onPressChange: (Boolean) -> Unit,
) {
  var isPressed by remember { mutableStateOf(false) }

  val fillBrush = when {
    highlighted -> Brush.radialGradient(
      colors = listOf(EmberGold.copy(alpha = 0.90f), Color(0xAA7A2F05)),
    )
    isPressed -> Brush.radialGradient(
      colors = listOf(accent.copy(alpha = 0.55f), Color(0xCC1B1520)),
    )
    else -> Brush.radialGradient(
      colors = listOf(Color(0x88241C2B), Color(0xAA0E0B12)),
    )
  }

  val borderColor = when {
    highlighted -> SunburstAmber
    isPressed -> accent
    else -> accent.copy(alpha = 0.50f)
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .size(size)
      .scale(if (isPressed) 0.92f else 1f)
      .clip(CircleShape)
      .background(fillBrush)
      .border(width = if (highlighted) 2.5.dp else 1.5.dp, color = borderColor, shape = CircleShape)
      .testTag(testTag)
      .semantics {
        contentDescription = desc
        role = Role.Button
      }
      .pointerInput(Unit) {
        awaitEachGesture {
          // Pointer down fires immediately on contact with zero tap-delay!
          val event = awaitPointerEvent()
          if (event.changes.any { it.pressed }) {
            isPressed = true
            onPressChange(true)
            do {
              val next = awaitPointerEvent()
            } while (next.changes.any { it.pressed })
            isPressed = false
            onPressChange(false)
          }
        }
      },
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (highlighted) Color(0xFF140D06) else if (isPressed) Color.White else accent,
        modifier = Modifier.size(if (label != null) 28.dp else 34.dp),
      )
      if (label != null) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
          ),
          color = if (highlighted) Color(0xFF140D06) else IvoryInk.copy(alpha = 0.92f),
        )
      }
    }
  }
}
