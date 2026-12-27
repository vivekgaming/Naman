package com.example

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppScreen
import com.example.ui.GameViewModel
import com.example.ui.components.ControlsGuideDialog
import com.example.ui.screens.FightScreen
import com.example.ui.screens.StageSelectScreen
import com.example.ui.screens.TitleScreen
import com.example.ui.theme.DuskbladeTheme

class MainActivity : ComponentActivity() {
  private val viewModel: GameViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    )
    WindowCompat.setDecorFitsSystemWindows(window, false)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      window.attributes = window.attributes.apply {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
      }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      window.attributes = window.attributes.apply {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
      }
    }
    configureImmersiveBars()

    setContent {
      DuskbladeTheme {
        val state by viewModel.uiState.collectAsStateWithLifecycle()

        when (val screen = state.screen) {
          AppScreen.Title -> TitleScreen(
            saveData = state.saveData,
            integrityWarning = state.integrityWarning,
            onPlay = viewModel::startQuickPlay,
            onStages = viewModel::openStageSelect,
            onToggleSound = viewModel::toggleSound,
            onShowGuide = { viewModel.setControlsGuideVisible(true) },
            onDismissIntegrityWarning = viewModel::dismissIntegrityWarning,
          )

          AppScreen.StageSelect -> StageSelectScreen(
            saveData = state.saveData,
            showResetConfirm = state.showResetConfirm,
            onBack = viewModel::returnToTitle,
            onSelectStage = viewModel::startStage,
            onRequestReset = { viewModel.setResetConfirmVisible(true) },
            onConfirmReset = viewModel::resetAllProgress,
            onCancelReset = { viewModel.setResetConfirmVisible(false) },
          )

          is AppScreen.Fight -> FightScreen(
            stageId = screen.stageId,
            soundEnabled = state.saveData.soundEnabled,
            onSoundEvent = viewModel::playSoundEvent,
            onToggleSound = viewModel::toggleSound,
            onMatchFinished = viewModel::recordMatchResult,
            onNextStage = viewModel::startStage,
            onOpenStageSelect = viewModel::openStageSelect,
            onReturnTitle = viewModel::returnToTitle,
          )
        }

        if (state.showControlsGuide) {
          ControlsGuideDialog(onDismiss = { viewModel.setControlsGuideVisible(false) })
        }
      }
    }
  }

  private fun configureImmersiveBars() {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(
      WindowInsetsCompat.Type.statusBars() or
        WindowInsetsCompat.Type.navigationBars() or
        WindowInsetsCompat.Type.captionBar(),
    )
  }

  override fun onResume() {
    super.onResume()
    configureImmersiveBars()
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) configureImmersiveBars()
  }
}
