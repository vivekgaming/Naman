package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.audio.SoundEngine
import com.example.data.AppScreen
import com.example.data.SaveData
import com.example.data.SecureSaveStore
import com.example.data.StageCatalog
import com.example.game.MatchResult
import com.example.game.SoundEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AppUiState(
  val screen: AppScreen = AppScreen.Title,
  val saveData: SaveData = SaveData(),
  val integrityWarning: Boolean = false,
  val showControlsGuide: Boolean = false,
  val showResetConfirm: Boolean = false,
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
  private val saveStore = SecureSaveStore(application)
  private val initialLoad = saveStore.load()
  val soundEngine = SoundEngine(initialEnabled = initialLoad.data.soundEnabled)

  private val _uiState = MutableStateFlow(
    AppUiState(
      saveData = initialLoad.data,
      integrityWarning = initialLoad.integrityFailed,
    ),
  )
  val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

  fun playSoundEvent(event: SoundEvent) {
    when (event) {
      SoundEvent.WHOOSH -> soundEngine.playWhoosh()
      SoundEvent.LIGHT_HIT -> soundEngine.playLightHit()
      SoundEvent.HEAVY_HIT -> soundEngine.playHeavyHit()
      SoundEvent.BLOCK -> soundEngine.playBlock()
      SoundEvent.SPECIAL -> soundEngine.playSpecial()
      SoundEvent.GONG -> soundEngine.playGong()
    }
  }

  fun openStageSelect() {
    soundEngine.playUiTap()
    _uiState.update { it.copy(screen = AppScreen.StageSelect) }
  }

  fun returnToTitle() {
    soundEngine.playUiTap()
    _uiState.update { it.copy(screen = AppScreen.Title) }
  }

  fun startQuickPlay() {
    soundEngine.playUiTap()
    val nextStage = _uiState.value.saveData.highestUnlockedStage
      .coerceIn(1, StageCatalog.stages.size)
    _uiState.update { it.copy(screen = AppScreen.Fight(nextStage)) }
  }

  fun startStage(stageId: Int) {
    val unlocked = _uiState.value.saveData.highestUnlockedStage
    if (stageId > unlocked) return
    soundEngine.playUiTap()
    _uiState.update { it.copy(screen = AppScreen.Fight(stageId)) }
  }

  fun toggleSound() {
    val nextEnabled = !_uiState.value.saveData.soundEnabled
    soundEngine.setEnabled(nextEnabled)
    if (nextEnabled) soundEngine.playUiTap()
    val updated = _uiState.value.saveData.copy(soundEnabled = nextEnabled)
    saveStore.save(updated)
    _uiState.update { it.copy(saveData = updated) }
  }

  fun setControlsGuideVisible(visible: Boolean) {
    soundEngine.playUiTap()
    _uiState.update { it.copy(showControlsGuide = visible) }
  }

  fun setResetConfirmVisible(visible: Boolean) {
    soundEngine.playUiTap()
    _uiState.update { it.copy(showResetConfirm = visible) }
  }

  fun dismissIntegrityWarning() {
    _uiState.update { it.copy(integrityWarning = false) }
  }

  fun resetAllProgress() {
    soundEngine.playUiTap()
    val currentSound = _uiState.value.saveData.soundEnabled
    val fresh = SaveData(soundEnabled = currentSound)
    saveStore.clear()
    saveStore.save(fresh)
    _uiState.update { it.copy(saveData = fresh, showResetConfirm = false, integrityWarning = false) }
  }

  fun recordMatchResult(result: MatchResult) {
    if (!result.playerWon) return
    val current = _uiState.value.saveData
    val previousStars = current.starsByStage[result.stageId] ?: 0
    val newStarsMap = current.starsByStage.toMutableMap().apply {
      put(result.stageId, maxOf(previousStars, result.starsEarned))
    }
    val nextUnlocked = if (result.stageId >= current.highestUnlockedStage) {
      (result.stageId + 1).coerceAtMost(StageCatalog.stages.size)
    } else {
      current.highestUnlockedStage
    }
    val updated = current.copy(
      highestUnlockedStage = nextUnlocked,
      starsByStage = newStarsMap,
      bestCombo = maxOf(current.bestCombo, result.bestCombo),
      totalWins = current.totalWins + 1,
    )
    saveStore.save(updated)
    _uiState.update { it.copy(saveData = updated) }
  }

  override fun onCleared() {
    soundEngine.release()
    super.onCleared()
  }
}
