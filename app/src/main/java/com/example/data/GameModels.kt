package com.example.data

import androidx.annotation.DrawableRes
import com.example.R

enum class ArenaTheme(
  val displayName: String,
  @DrawableRes val backgroundRes: Int,
  val rimColorHex: Long,
  val floorLineHex: Long,
  val particleHex: Long,
) {
  COURTYARD(
    displayName = "Stone Courtyard",
    backgroundRes = R.drawable.img_arena_courtyard,
    rimColorHex = 0xFFFFBA66,
    floorLineHex = 0xFF3E3538,
    particleHex = 0xFFFFB74D,
  ),
  BAMBOO(
    displayName = "Bamboo Mist",
    backgroundRes = R.drawable.img_arena_bamboo,
    rimColorHex = 0xFF94F0DC,
    floorLineHex = 0xFF294240,
    particleHex = 0xFFC2F7E9,
  ),
  SHRINE(
    displayName = "Eclipse Peak",
    backgroundRes = R.drawable.img_arena_shrine,
    rimColorHex = 0xFFFF7A5A,
    floorLineHex = 0xFF472C33,
    particleHex = 0xFFFF964F,
  ),
}

enum class HeadgearStyle {
  HEADBAND,     // Kuro (player)
  TOP_KNOT,     // Taro
  HAIR_FLOW,    // Hana
  CONICAL_HAT,  // Kenji
  SPIKED_MASK,  // Ren
  HORNED_CROWN, // Sora
}

enum class StageTaskType(val description: String) {
  LAND_SPECIAL("Land 1 Special Move"),
  BLOCK_ATTACKS("Block 3 Attacks"),
  WIN_WITH_HP("Win with 40%+ Health"),
  COMBO_3("Land a 3-Hit Combo"),
  WIN_FAST("Win in Under 45s"),
}

data class StageConfig(
  val id: Int,
  val name: String,
  val opponentName: String,
  val opponentTitle: String,
  val arena: ArenaTheme,
  val headgear: HeadgearStyle,
  val sashColorHex: Long,
  val opponentMaxHp: Float,
  val aiAggression: Float,      // 0..1 frequency of attacks
  val aiBlockChance: Float,     // 0..1 chance to guard incoming strikes
  val aiSpecialChance: Float,   // 0..1 chance to unleash special when charged
  val aiDecisionInterval: Float,// seconds between AI decisions (higher = easier)
  val aiDamageScale: Float,     // keeps early stages fair & welcoming
  val task: StageTaskType,
  val roundDurationSeconds: Int = 60,
  val roundsToWin: Int = 2,
)

object StageCatalog {
  val stages: List<StageConfig> = listOf(
    StageConfig(
      id = 1,
      name = "Stone Courtyard",
      opponentName = "TARO",
      opponentTitle = "The Apprentice",
      arena = ArenaTheme.COURTYARD,
      headgear = HeadgearStyle.TOP_KNOT,
      sashColorHex = 0xFFE8A838,
      opponentMaxHp = 85f,
      aiAggression = 0.30f,
      aiBlockChance = 0.14f,
      aiSpecialChance = 0.25f,
      aiDecisionInterval = 0.62f,
      aiDamageScale = 0.72f,
      task = StageTaskType.LAND_SPECIAL,
    ),
    StageConfig(
      id = 2,
      name = "Bamboo Mist",
      opponentName = "HANA",
      opponentTitle = "The Wind Step",
      arena = ArenaTheme.BAMBOO,
      headgear = HeadgearStyle.HAIR_FLOW,
      sashColorHex = 0xFF3CC6B0,
      opponentMaxHp = 95f,
      aiAggression = 0.42f,
      aiBlockChance = 0.22f,
      aiSpecialChance = 0.38f,
      aiDecisionInterval = 0.50f,
      aiDamageScale = 0.80f,
      task = StageTaskType.BLOCK_ATTACKS,
    ),
    StageConfig(
      id = 3,
      name = "Lantern Bridge",
      opponentName = "KENJI",
      opponentTitle = "The Iron Palm",
      arena = ArenaTheme.COURTYARD,
      headgear = HeadgearStyle.CONICAL_HAT,
      sashColorHex = 0xFF4C8EFF,
      opponentMaxHp = 105f,
      aiAggression = 0.48f,
      aiBlockChance = 0.30f,
      aiSpecialChance = 0.46f,
      aiDecisionInterval = 0.44f,
      aiDamageScale = 0.88f,
      task = StageTaskType.WIN_WITH_HP,
    ),
    StageConfig(
      id = 4,
      name = "Crimson Shrine",
      opponentName = "REN",
      opponentTitle = "The Ember Blade",
      arena = ArenaTheme.SHRINE,
      headgear = HeadgearStyle.SPIKED_MASK,
      sashColorHex = 0xFFF04E3E,
      opponentMaxHp = 112f,
      aiAggression = 0.56f,
      aiBlockChance = 0.34f,
      aiSpecialChance = 0.55f,
      aiDecisionInterval = 0.39f,
      aiDamageScale = 0.94f,
      task = StageTaskType.COMBO_3,
    ),
    StageConfig(
      id = 5,
      name = "Eclipse Peak",
      opponentName = "SORA",
      opponentTitle = "The Grandmaster",
      arena = ArenaTheme.SHRINE,
      headgear = HeadgearStyle.HORNED_CROWN,
      sashColorHex = 0xFFDCE6F2,
      opponentMaxHp = 122f,
      aiAggression = 0.64f,
      aiBlockChance = 0.40f,
      aiSpecialChance = 0.64f,
      aiDecisionInterval = 0.34f,
      aiDamageScale = 1.0f,
      task = StageTaskType.WIN_FAST,
    ),
  )

  fun byId(id: Int): StageConfig = stages.firstOrNull { it.id == id } ?: stages.first()
}

data class SaveData(
  val highestUnlockedStage: Int = 1,
  val starsByStage: Map<Int, Int> = emptyMap(),
  val bestCombo: Int = 0,
  val totalWins: Int = 0,
  val soundEnabled: Boolean = true,
) {
  val totalStars: Int get() = starsByStage.values.sum()
  val maxStars: Int get() = StageCatalog.stages.size * 3
}

data class SaveLoadResult(
  val data: SaveData,
  val integrityFailed: Boolean = false,
)

sealed interface AppScreen {
  data object Title : AppScreen
  data object StageSelect : AppScreen
  data class Fight(val stageId: Int) : AppScreen
}
