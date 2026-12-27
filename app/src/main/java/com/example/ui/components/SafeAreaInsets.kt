package com.example.ui.components

import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Computes safe padding combining display cutout insets and API 31+ rounded corner clearances
 * so HUD bars, timers, and touch controls stay clear of notches, punch-holes, and curved edges
 * while the game renders edge-to-edge in immersive full-screen mode.
 */
@Composable
fun rememberSafeScreenPadding(
  minHorizontal: Dp = 16.dp,
  minTop: Dp = 10.dp,
  minBottom: Dp = 12.dp,
): PaddingValues {
  val view = LocalView.current
  val density = LocalDensity.current
  val layoutDirection = LocalLayoutDirection.current
  val cutout = WindowInsets.displayCutout.asPaddingValues()

  // Stored as [topLeft, topRight, bottomRight, bottomLeft] in pixels
  var cornerRadiiPx by remember { mutableStateOf(intArrayOf(0, 0, 0, 0)) }

  DisposableEffect(view) {
    fun readCorners() {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val insets = view.rootWindowInsets ?: return
        val next = intArrayOf(
          insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0,
          insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0,
          insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0,
          insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0,
        )
        if (!next.contentEquals(cornerRadiiPx)) {
          cornerRadiiPx = next
        }
      }
    }

    readCorners()
    val listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> readCorners() }
    view.addOnLayoutChangeListener(listener)
    onDispose {
      view.removeOnLayoutChangeListener(listener)
    }
  }

  val cornerTL = with(density) { (cornerRadiiPx[0] * 0.55f).toDp() }
  val cornerTR = with(density) { (cornerRadiiPx[1] * 0.55f).toDp() }
  val cornerBR = with(density) { (cornerRadiiPx[2] * 0.55f).toDp() }
  val cornerBL = with(density) { (cornerRadiiPx[3] * 0.55f).toDp() }

  val isRtl = layoutDirection == LayoutDirection.Rtl
  val leftCorner = maxOf(cornerTL, cornerBL)
  val rightCorner = maxOf(cornerTR, cornerBR)
  val startCorner = if (isRtl) rightCorner else leftCorner
  val endCorner = if (isRtl) leftCorner else rightCorner
  val topCorner = maxOf(cornerTL, cornerTR) * 0.45f
  val bottomCorner = maxOf(cornerBL, cornerBR) * 0.45f

  val start = maxOf(minHorizontal, cutout.calculateStartPadding(layoutDirection) + 8.dp, startCorner + 6.dp)
  val end = maxOf(minHorizontal, cutout.calculateEndPadding(layoutDirection) + 8.dp, endCorner + 6.dp)
  val top = maxOf(minTop, cutout.calculateTopPadding() + 4.dp, topCorner + 4.dp)
  val bottom = maxOf(minBottom, cutout.calculateBottomPadding() + 4.dp, bottomCorner + 4.dp)

  return PaddingValues(start = start, top = top, end = end, bottom = bottom)
}
