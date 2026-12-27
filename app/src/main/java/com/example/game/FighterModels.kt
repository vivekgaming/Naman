package com.example.game

enum class FighterAction {
  IDLE,
  WALK_FORWARD,
  WALK_BACK,
  JUMP,
  CROUCH,
  BLOCK,
  CROUCH_BLOCK,
  PUNCH,
  KICK,
  CROUCH_KICK,
  JUMP_KICK,
  SPECIAL,
  HITSTUN,
  BLOCKSTUN,
  KNOCKDOWN,
  VICTORY,
}

enum class MoveHeight { HIGH, MID, LOW }

data class MoveSpec(
  val action: FighterAction,
  val startup: Float,
  val active: Float,
  val recovery: Float,
  val damage: Float,
  val reach: Float,
  val knockbackX: Float,
  val hitstun: Float,
  val blockstun: Float,
  val energyGainHit: Float,
  val energyGainBlock: Float,
  val height: MoveHeight,
  val lungeSpeed: Float = 0f,
  val hitstop: Float = 0.045f,
  val shakePower: Float = 7f,
) {
  val totalDuration: Float get() = startup + active + recovery
}

object MoveCatalog {
  val punch = MoveSpec(
    action = FighterAction.PUNCH,
    startup = 0.07f,
    active = 0.09f,
    recovery = 0.14f,
    damage = 9f,
    reach = 132f,
    knockbackX = 190f,
    hitstun = 0.25f,
    blockstun = 0.13f,
    energyGainHit = 12f,
    energyGainBlock = 6f,
    height = MoveHeight.HIGH,
    lungeSpeed = 120f,
    hitstop = 0.032f,
    shakePower = 5.5f,
  )

  val kick = MoveSpec(
    action = FighterAction.KICK,
    startup = 0.11f,
    active = 0.11f,
    recovery = 0.21f,
    damage = 14f,
    reach = 172f,
    knockbackX = 320f,
    hitstun = 0.34f,
    blockstun = 0.18f,
    energyGainHit = 16f,
    energyGainBlock = 8f,
    height = MoveHeight.MID,
    lungeSpeed = 170f,
    hitstop = 0.048f,
    shakePower = 9f,
  )

  val crouchKick = MoveSpec(
    action = FighterAction.CROUCH_KICK,
    startup = 0.10f,
    active = 0.12f,
    recovery = 0.20f,
    damage = 12f,
    reach = 166f,
    knockbackX = 270f,
    hitstun = 0.36f,
    blockstun = 0.16f,
    energyGainHit = 14f,
    energyGainBlock = 7f,
    height = MoveHeight.LOW,
    lungeSpeed = 130f,
    hitstop = 0.044f,
    shakePower = 8f,
  )

  val jumpKick = MoveSpec(
    action = FighterAction.JUMP_KICK,
    startup = 0.07f,
    active = 0.18f,
    recovery = 0.15f,
    damage = 13f,
    reach = 158f,
    knockbackX = 260f,
    hitstun = 0.30f,
    blockstun = 0.15f,
    energyGainHit = 15f,
    energyGainBlock = 7f,
    height = MoveHeight.MID,
    lungeSpeed = 90f,
    hitstop = 0.042f,
    shakePower = 8f,
  )

  val special = MoveSpec(
    action = FighterAction.SPECIAL,
    startup = 0.12f,
    active = 0.18f,
    recovery = 0.24f,
    damage = 28f,
    reach = 225f,
    knockbackX = 520f,
    hitstun = 0.50f,
    blockstun = 0.26f,
    energyGainHit = 0f,
    energyGainBlock = 0f,
    height = MoveHeight.MID,
    lungeSpeed = 520f,
    hitstop = 0.085f,
    shakePower = 18f,
  )

  fun forAction(action: FighterAction): MoveSpec? = when (action) {
    FighterAction.PUNCH -> punch
    FighterAction.KICK -> kick
    FighterAction.CROUCH_KICK -> crouchKick
    FighterAction.JUMP_KICK -> jumpKick
    FighterAction.SPECIAL -> special
    else -> null
  }
}

enum class AttackButton {
  PUNCH,
  KICK,
  SPECIAL,
  JUMP,
}

data class ControlInput(
  val moveLeft: Boolean = false,
  val moveRight: Boolean = false,
  val crouch: Boolean = false,
  val block: Boolean = false,
  val jumpPressed: Boolean = false,
  val punchPressed: Boolean = false,
  val kickPressed: Boolean = false,
  val specialPressed: Boolean = false,
)

data class ScarfNode(var x: Float, var y: Float)

data class FighterState(
  val isPlayer: Boolean,
  var x: Float,
  var y: Float,
  var vx: Float = 0f,
  var vy: Float = 0f,
  var facingRight: Boolean,
  val maxHp: Float,
  var hp: Float,
  var ghostHp: Float,
  var energy: Float = 0f,
  var action: FighterAction = FighterAction.IDLE,
  var actionTimer: Float = 0f,
  var stunTimer: Float = 0f,
  var hasConnectedThisMove: Boolean = false,
  var flashTimer: Float = 0f,
  var comboCount: Int = 0,
  var animClock: Float = 0f,
  val scarf: MutableList<ScarfNode> = mutableListOf(),
) {
  val isGrounded: Boolean get() = y >= ArenaBounds.FLOOR_Y - 0.5f
  val isAttacking: Boolean get() = MoveCatalog.forAction(action) != null
  val isStunned: Boolean get() = action == FighterAction.HITSTUN || action == FighterAction.BLOCKSTUN || action == FighterAction.KNOCKDOWN
  val isBlocking: Boolean get() = action == FighterAction.BLOCK || action == FighterAction.CROUCH_BLOCK
  val isCrouching: Boolean get() = action == FighterAction.CROUCH || action == FighterAction.CROUCH_BLOCK || action == FighterAction.CROUCH_KICK
}

data class ParticleFx(
  var x: Float,
  var y: Float,
  var vx: Float,
  var vy: Float,
  var life: Float,
  val maxLife: Float,
  val size: Float,
  val colorHex: Long,
  val gravity: Float = 420f,
)

data class ShockRingFx(
  val x: Float,
  val y: Float,
  var radius: Float,
  val maxRadius: Float,
  var life: Float,
  val maxLife: Float,
  val colorHex: Long,
  val strokeWidth: Float = 6f,
)

data class FloatingTextFx(
  val text: String,
  var x: Float,
  var y: Float,
  var vy: Float,
  var life: Float,
  val maxLife: Float,
  val colorHex: Long,
  val isBig: Boolean = false,
)

data class SwingArcFx(
  val x: Float,
  val y: Float,
  val facingRight: Boolean,
  val radius: Float,
  val startDeg: Float,
  val sweepDeg: Float,
  var life: Float,
  val maxLife: Float,
  val colorHex: Long,
  val thickness: Float,
)

enum class MatchPhase {
  ROUND_INTRO,
  FIGHTING,
  ROUND_END,
  MATCH_OVER,
}

enum class SoundEvent {
  WHOOSH,
  LIGHT_HIT,
  HEAVY_HIT,
  BLOCK,
  SPECIAL,
  GONG,
}

data class MatchResult(
  val playerWon: Boolean,
  val isDraw: Boolean,
  val stageId: Int,
  val starsEarned: Int,
  val taskCompleted: Boolean,
  val taskDescription: String,
  val bestCombo: Int,
  val clearTimeSeconds: Float,
  val remainingHpPercent: Int,
)

object ArenaBounds {
  const val WIDTH = 1280f
  const val HEIGHT = 720f
  const val FLOOR_Y = 582f
  const val LEFT_WALL = 92f
  const val RIGHT_WALL = 1188f
  const val MIN_SEPARATION = 68f
}
